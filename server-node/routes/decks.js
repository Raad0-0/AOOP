// server/routes/decks.js
const express = require("express");
const router = express.Router();
const pool = require("../db/db");


function noStore(res) {
  res.set("Cache-Control", "no-store");
  res.set("Pragma", "no-cache");
  res.set("Expires", "0");
  return res;
}


// Auth
function requireAuth(req, res, next) {
  const hdr = req.headers.authorization || "";
  const [, token] = hdr.split(" ");
  if (!token) return res.status(401).json({ error: "Missing token" });
  try {
    const jwt = require("jsonwebtoken");
    const JWT_SECRET = process.env.JWT_SECRET || "dev-secret";
    const payload = jwt.verify(token, JWT_SECRET);
    req.user = { user_id: payload.sub, role: payload.role };
    return next();
  } catch {
    return res.status(401).json({ error: "Invalid or expired token" });
  }
}

// Normalize audience aliases to enum values ('kids', 'general_users')
function normalizeAudience(aud) {
  if (!aud) return null;
  const v = String(aud).toLowerCase().replaceAll("-", "_");
  if (v === "kids" || v === "kid") return "kids";
  if (v === "general_users" || v === "generalusers") return "general_users";
  return null; // let DB default
}



// GET /decks/public?audience=general_users — browse public decks
// If open browsing is desired, remove requireAuth.
router.get("/public", requireAuth, async (req, res) => {
  try {
    const aud = normalizeAudience(req.query.audience) || "general_users";
    const q = `
      select d.deck_id as id,
             d.name, d.description, d.audience,
             d.updated_at as "updatedAt",
             (select count(*)::int from flashcards f where f.deck_id = d.deck_id) as "cardCount"
        from decks d
       where d.audience = $1::flashcard_audience
       order by d.updated_at desc
    `;
    const { rows } = await pool.query(q, [aud]);
    return res.json(rows);
  } catch (e) {
    console.error("GET /decks/public error:", e);
    return res.status(500).json({ error: "Internal server error" });
  }
});

// GET /decks — mine
router.get("/", requireAuth, async (req, res) => {
  try {
    console.log("GET /decks user:", req.user.user_id); // TEMP: remove after testing
    const q = `
      select d.deck_id as id,
             d.name, d.description, d.audience,
             d.updated_at as "updatedAt",
             (select count(*)::int from flashcards f where f.deck_id = d.deck_id) as "cardCount"
        from decks d
       where d.owner_id = $1
       order by d.updated_at desc
    `;
    const { rows } = await pool.query(q, [req.user.user_id]);
    return noStore(res).json(rows);
  } catch (e) {
    console.error("GET /decks error:", e);
    return res.status(500).json({ error: "Internal server error" });
  }
});

// GET /decks/:id — fetch specific deck
// Owners always see their deck; non-owners can read general_users decks (read-only).
router.get("/:id", requireAuth, async (req, res) => {
  try {
    console.log("GET /decks/:id user:", req.user.user_id, "id:", req.params.id); // TEMP
    const id = req.params.id;
    const q = `
      select d.deck_id as id,
             d.name, d.description, d.audience, d.owner_id,
             d.updated_at as "updatedAt",
             (select count(*)::int from flashcards f where f.deck_id = d.deck_id) as "cardCount"
        from decks d
       where d.deck_id = $1
    `;
    const { rows } = await pool.query(q, [id]);
    if (!rows.length) return res.status(404).json({ error: "Deck not found" });

    const deck = rows[0];
    const isOwner = deck.owner_id === req.user.user_id;
    const isPublic = deck.audience === "general_users";
    if (!isOwner && !isPublic) return res.status(403).json({ error: "Forbidden" });

    delete deck.owner_id;
    return noStore(res).json(deck);
  } catch (e) {
    console.error("GET /decks/:id error:", e);
    return res.status(500).json({ error: "Internal server error" });
  }
});

// POST /decks — create + RT emit
router.post("/", requireAuth, express.json(), async (req, res) => {
  try {
    const { name, description = "", audience = null } = req.body || {};
    if (!name || !name.trim()) return res.status(400).json({ error: "name is required" });
    const norm = normalizeAudience(audience);

    const q = `
      insert into decks (owner_id, name, description, audience)
      values ($1,$2,$3, coalesce($4, 'general_users')::flashcard_audience)
      returning deck_id as id, name, description, audience,
                updated_at as "updatedAt",
                0 as "cardCount"
    `;
    const { rows } = await pool.query(q, [req.user.user_id, name.trim(), description, norm]);
    const deck = rows[0];

    const io = req.app.get("io");
    if (io) io.emit("deck:changed", { type: "created", deck });

    return res.status(201).json(deck);
  } catch (e) {
    if (e.code === "23505") return res.status(409).json({ error: "Deck name already exists" });
    console.error("POST /decks error:", e);
    return res.status(500).json({ error: e.message || "Internal server error" });
  }
});

// PATCH /decks/:id — update + RT emit (owner only)
router.patch("/:id", requireAuth, express.json(), async (req, res) => {
  try {
    const id = req.params.id;
    const { name, description, audience } = req.body || {};
    const norm = normalizeAudience(audience);

    const q = `
      update decks
         set name = coalesce($2, name),
             description = coalesce($3, description),
             audience = coalesce($4, audience),
             updated_at = now()
       where deck_id = $1 and owner_id = $5
   returning deck_id as id, name, description, audience,
             updated_at as "updatedAt",
             (select count(*)::int from flashcards f where f.deck_id = decks.deck_id) as "cardCount"
    `;
    const params = [id, name?.trim() || null, description ?? null, norm, req.user.user_id];
    const { rows } = await pool.query(q, params);
    if (!rows.length) return res.status(404).json({ error: "Deck not found" });

    const deck = rows[0];

    const io = req.app.get("io");
    if (io) io.emit("deck:changed", { type: "updated", deck });

    return res.json(deck);
  } catch (e) {
    console.error("PATCH /decks/:id error:", e);
    return res.status(500).json({ error: e.message || "Internal server error" });
  }
});

// DELETE /decks/:id — delete + RT emit (owner only)
router.delete("/:id", requireAuth, async (req, res) => {
  try {
    const id = req.params.id;
    const { rowCount } = await pool.query(
      `delete from decks where deck_id=$1 and owner_id=$2`,
      [id, req.user.user_id]
    );
    if (!rowCount) return res.status(404).json({ error: "Deck not found" });

    const io = req.app.get("io");
    if (io) io.emit("deck:changed", { type: "deleted", id });

    return res.status(204).end();
  } catch (e) {
    console.error("DELETE /decks/:id error:", e);
    return res.status(500).json({ error: e.message || "Internal server error" });
  }
});

module.exports = router;
