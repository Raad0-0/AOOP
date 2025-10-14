// server/routes/flashcards.js
const express = require("express");
const router = express.Router();
const pool = require("../db/db");
const jwt = require("jsonwebtoken");

const JWT_SECRET = process.env.JWT_SECRET || "dev-secret";

/* ---------- Auth ---------- */
function requireAuth(req, res, next) {
  const hdr = req.headers.authorization || "";
  const [, token] = hdr.split(" ");
  if (!token) return res.status(401).json({ error: "Missing token" });
  try {
    const payload = jwt.verify(token, JWT_SECRET);
    req.user = { user_id: payload.sub, role: payload.role };
    return next();
  } catch {
    return res.status(401).json({ error: "Invalid or expired token" });
  }
}

/* ---------- Ownership helpers ---------- */
async function ownsDeck(userId, deckId) {
  const r = await pool.query(
    `select 1 from decks where deck_id=$1 and owner_id=$2`,
    [deckId, userId]
  );
  return r.rowCount > 0;
}
async function ownsCard(userId, cardId) {
  const r = await pool.query(
    `select 1
       from flashcards f
       join decks d on d.deck_id = f.deck_id
      where f.flashcard_id = $1
        and d.owner_id = $2`,
    [cardId, userId]
  );
  return r.rowCount > 0;
}
async function getDeckAudience(deckId) {
  const r = await pool.query(
    `select audience from decks where deck_id=$1`,
    [deckId]
  );
  return r.rows[0]?.audience || null;
}

/* ---------- Public read (non-owner) ---------- */
// MUST be above owner GET so it is not shadowed
// GET /decks/:id/flashcards/public — read-only for general_users decks
router.get("/decks/:id/flashcards/public", requireAuth, async (req, res) => {
  try {
    const deckId = req.params.id;
    const deck = await pool.query(
      `select audience from decks where deck_id=$1`,
      [deckId]
    );
    if (!deck.rows.length) return res.status(404).json({ error: "Deck not found" });
    if (deck.rows[0].audience !== "general_users") {
      return res.status(403).json({ error: "Forbidden" });
    }

    const { rows } = await pool.query(
      `select f.flashcard_id as id,
              f.deck_id        as "deckId",
              f.audience       as audience,
              f.question       as question,
              f.question_media_url as "questionMediaUrl",
              f.answer         as answer,
              f.answer_media_url   as "answerMediaUrl",
              f.updated_at     as "updatedAt"
         from flashcards f
        where f.deck_id = $1
        order by f.updated_at desc`,
      [deckId]
    );
    return res.json(rows);
  } catch (e) {
    console.error("GET /decks/:id/flashcards/public error:", e);
    return res.status(500).json({ error: "Internal server error" });
  }
});

/* ---------- Owner-scoped read ---------- */
// GET /decks/:id/flashcards — owner only
router.get("/decks/:id/flashcards", requireAuth, async (req, res) => {
  try {
    const deckId = req.params.id;
    if (!(await ownsDeck(req.user.user_id, deckId))) {
      return res.status(404).json({ error: "Deck not found" });
    }
    const { rows } = await pool.query(
      `select f.flashcard_id as id,
              f.deck_id        as "deckId",
              f.audience       as audience,
              f.question       as question,
              f.question_media_url as "questionMediaUrl",
              f.answer         as answer,
              f.answer_media_url   as "answerMediaUrl",
              f.updated_at     as "updatedAt"
         from flashcards f
        where f.deck_id = $1
        order by f.updated_at desc`,
      [deckId]
    );
    return res.json(rows);
  } catch (e) {
    console.error("GET /decks/:id/flashcards error:", e);
    return res.status(500).json({ error: "Internal server error" });
  }
});

/* ---------- Create (owner) ---------- */
// POST /decks/:id/flashcards
router.post("/decks/:id/flashcards", requireAuth, express.json(), async (req, res) => {
  try {
    const deckId = req.params.id;
    if (!(await ownsDeck(req.user.user_id, deckId))) {
      return res.status(404).json({ error: "Deck not found" });
    }

    const deckAudience = await getDeckAudience(deckId);
    const { question, questionMediaUrl, answer, answerMediaUrl, audience: reqAudience } = req.body || {};

    const hasQ = (question && question.trim()) || (questionMediaUrl && String(questionMediaUrl).trim());
    const hasA = (answer && answer.trim()) || (answerMediaUrl && String(answerMediaUrl).trim());
    if (!hasQ || !hasA) {
      return res.status(400).json({ error: "Provide text or image for both question and answer" });
    }

    const audience = reqAudience || deckAudience;
    if (!["kids", "general_users"].includes(audience)) {
      return res.status(400).json({ error: "audience must be 'kids' or 'general_users'" });
    }
    if (audience !== deckAudience) {
      return res.status(400).json({ error: `Flashcard audience must match deck audience (${deckAudience})` });
    }

    const { rows } = await pool.query(
      `insert into flashcards
         (deck_id, creator_id, audience, question, question_media_url, answer, answer_media_url)
       values
         ($1, $2, $3, $4, $5, $6, $7)
       returning flashcard_id as id,
                 deck_id        as "deckId",
                 audience       as audience,
                 question       as question,
                 question_media_url as "questionMediaUrl",
                 answer         as answer,
                 answer_media_url   as "answerMediaUrl",
                 updated_at     as "updatedAt"`,
      [
        deckId,
        req.user.user_id,
        audience,
        question?.toString().trim() || null,
        questionMediaUrl?.toString().trim() || null,
        answer?.toString().trim() || null,
        answerMediaUrl?.toString().trim() || null
      ]
    );
    const card = rows[0];

    const io = req.app.get("io");
    if (io) io.emit("flashcard:changed", { type: "created", deckId: String(deckId), card });

    return res.status(201).json(card);
  } catch (e) {
    console.error("POST /decks/:id/flashcards error:", e);
    return res.status(500).json({ error: "Internal server error" });
  }
});

/* ---------- Update (owner) ---------- */
// PATCH /flashcards/:id
router.patch("/flashcards/:id", requireAuth, express.json(), async (req, res) => {
  try {
    const id = req.params.id;
    if (!(await ownsCard(req.user.user_id, id))) {
      return res.status(404).json({ error: "Flashcard not found" });
    }

    let { question, questionMediaUrl, answer, answerMediaUrl } = req.body || {};

    if (typeof question !== "undefined") {
      question = (question == null) ? null : String(question).trim();
      if (question === "") question = null;
    }
    if (typeof answer !== "undefined") {
      answer = (answer == null) ? null : String(answer).trim();
      if (answer === "") answer = null;
    }

    const qmu = (typeof questionMediaUrl === "undefined")
      ? undefined
      : (() => {
          if (questionMediaUrl == null) return null;
          const t = String(questionMediaUrl).trim();
          return t === "" ? null : t;
        })();

    const amu = (typeof answerMediaUrl === "undefined")
      ? undefined
      : (() => {
          if (answerMediaUrl == null) return null;
          const t = String(answerMediaUrl).trim();
          return t === "" ? null : t;
        })();

    const sets = [];
    const args = [id];
    let i = 2;

    if (typeof question !== "undefined") { sets.push(`question = $${i++}`); args.push(question); }
    if (typeof qmu !== "undefined")      { sets.push(`question_media_url = $${i++}::text`); args.push(qmu); }
    if (typeof answer !== "undefined")   { sets.push(`answer = $${i++}`); args.push(answer); }
    if (typeof amu !== "undefined")      { sets.push(`answer_media_url = $${i++}::text`); args.push(amu); }

    if (!sets.length) return res.status(400).json({ error: "No fields to update" });
    sets.push(`updated_at = now()`);

    const sql = `
      update flashcards
         set ${sets.join(", ")}
       where flashcard_id = $1
     returning flashcard_id as id,
               deck_id        as "deckId",
               audience       as audience,
               question       as question,
               question_media_url as "questionMediaUrl",
               answer         as answer,
               answer_media_url   as "answerMediaUrl",
               updated_at     as "updatedAt"
    `;
    const { rows } = await pool.query(sql, args);
    if (!rows.length) return res.status(404).json({ error: "Flashcard not found" });

    const card = rows[0];
    const io = req.app.get("io");
    if (io) io.emit("flashcard:changed", { type: "updated", deckId: String(card.deckId || card["deckId"]), card });

    return res.json(card);
  } catch (e) {
    console.error("PATCH /flashcards/:id error:", e);
    return res.status(500).json({ error: "Internal server error" });
  }
});

/* ---------- Delete (owner) ---------- */
// DELETE /flashcards/:id
router.delete("/flashcards/:id", requireAuth, async (req, res) => {
  try {
    const id = req.params.id;
    if (!(await ownsCard(req.user.user_id, id))) {
      return res.status(404).json({ error: "Flashcard not found" });
    }

    const prev = await pool.query(`select deck_id from flashcards where flashcard_id=$1`, [id]);
    const deckId = prev.rows[0]?.deck_id;

    const { rowCount } = await pool.query(
      `delete from flashcards where flashcard_id=$1`,
      [id]
    );
    if (!rowCount) return res.status(404).json({ error: "Flashcard not found" });

    const io = req.app.get("io");
    if (io) io.emit("flashcard:changed", { type: "deleted", deckId: String(deckId), id: String(id) });

    return res.status(204).end();
  } catch (e) {
    console.error("DELETE /flashcards/:id error:", e);
    return res.status(500).json({ error: "Internal server error" });
  }
});

module.exports = router;
