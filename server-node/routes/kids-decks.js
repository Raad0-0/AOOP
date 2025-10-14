// routes/kids-decks.js
const express = require("express");
const router = express.Router();
const pool = require("../db/db");
const jwt = require("jsonwebtoken");

const JWT_SECRET = process.env.JWT_SECRET || "dev-secret";

/* Auth */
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

/* GET /kids/decks/public — list kids decks */
router.get("/decks/public", requireAuth, async (_req, res) => {
  try {
    const q = `
      select d.deck_id as id,
             d.name, d.description, d.audience,
             d.updated_at as "updatedAt",
             (select count(*)::int from flashcards f where f.deck_id = d.deck_id) as "cardCount"
        from decks d
       where d.audience = 'kids'
       order by d.updated_at desc
    `;
    const { rows } = await pool.query(q);
    return res.json(rows);
  } catch (e) {
    console.error("GET /kids/decks/public error:", e);
    return res.status(500).json({ error: "Internal server error" });
  }
});

/* GET /kids/decks/:id/flashcards/public — read kids deck cards */
router.get("/decks/:id/flashcards/public", requireAuth, async (req, res) => {
  try {
    const deckId = req.params.id;
    const d = await pool.query(`select audience from decks where deck_id=$1`, [deckId]);
    if (!d.rows.length) return res.status(404).json({ error: "Deck not found" });
    if (d.rows[0].audience !== "kids") return res.status(403).json({ error: "Forbidden" });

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
    console.error("GET /kids/decks/:id/flashcards/public error:", e);
    return res.status(500).json({ error: "Internal server error" });
  }
});

module.exports = router;
