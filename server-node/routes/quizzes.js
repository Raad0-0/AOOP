const express = require("express");
const router = express.Router();
const pool = require("../db/db");
const jwt = require("jsonwebtoken");
const JWT_SECRET = process.env.JWT_SECRET || "dev-secret";

function noStore(res) {
  res.set("Cache-Control", "no-store");
  res.set("Pragma", "no-cache");
  res.set("Expires", "0");
  return res;
}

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




// NEW: GET /quizzes/all (everyone)
router.get("/all", requireAuth, async (_req, res) => {
  try {
    const { rows } = await pool.query(
      `select q.quiz_id as id,
              q.title,
              q.description,
              q.updated_at as "updatedAt",
              (select count(*)::int from quiz_questions qq where qq.quiz_id = q.quiz_id) as "questionCount"
         from quizzes q
        order by q.updated_at desc`
    );
    return res.json(rows);
  } catch (e) {
    console.error("GET /quizzes/all error:", e);
    return res.status(500).json({ error: "Internal server error" });
  }
});

// Existing: GET /quizzes (mine)
router.get("/", requireAuth, async (req, res) => {
  try {
    console.log("GET /quizzes user:", req.user.user_id); // TEMP
    const { rows } = await pool.query(
      `select q.quiz_id as id,
              q.title,
              q.description,
              q.updated_at as "updatedAt",
              (select count(*)::int from quiz_questions qq where qq.quiz_id = q.quiz_id) as "questionCount"
         from quizzes q
        where q.creator_id = $1
        order by q.updated_at desc`,
      [req.user.user_id]
    );
    return noStore(res).json(rows);
  } catch (e) {
    console.error("GET /quizzes error:", e);
    return res.status(500).json({ error: "Internal server error" });
  }
});


// POST /quizzes
router.post("/", requireAuth, express.json(), async (req, res) => {
  try {
    const { title, description = "" } = req.body || {};
    if (!title?.trim()) return res.status(400).json({ error: "title is required" });
    const { rows } = await pool.query(
      `insert into quizzes (creator_id, title, description)
       values ($1,$2,$3)
       returning quiz_id as id, title, description, updated_at as "updatedAt", 0 as "questionCount"`,
      [req.user.user_id, title.trim(), description]
    );
    const quiz = rows[0];
    const io = req.app.get("io");
    if (io) io.emit("quiz:changed", { type: "created", quiz });
    return res.status(201).json(quiz);
  } catch (e) {
    console.error("POST /quizzes error:", e);
    return res.status(500).json({ error: "Internal server error" });
  }
});

// PATCH /quizzes/:id
router.patch("/:id", requireAuth, express.json(), async (req, res) => {
  try {
    console.log("PATCH /quizzes/:id user:", req.user.user_id, "id:", req.params.id); // TEMP
    const id = req.params.id;
    const { title, description } = req.body || {};
    const { rows } = await pool.query(
      `update quizzes
          set title = coalesce($2, title),
              description = coalesce($3, description),
              updated_at = now()
        where quiz_id = $1 and creator_id = $4
      returning quiz_id as id, title, description, updated_at as "updatedAt",
                (select count(*)::int from quiz_questions qq where qq.quiz_id = quizzes.quiz_id) as "questionCount"`,
      [id, title?.trim() || null, description ?? null, req.user.user_id]
    );
    if (!rows.length) return res.status(404).json({ error: "Quiz not found" });
    const quiz = rows[0];
    const io = req.app.get("io");
    if (io) io.emit("quiz:changed", { type: "updated", quiz });
    return noStore(res).json(quiz);
  } catch (e) {
    console.error("PATCH /quizzes/:id error:", e);
    return res.status(500).json({ error: "Internal server error" });
  }
});

// DELETE /quizzes/:id
router.delete("/:id", requireAuth, async (req, res) => {
  try {
    console.log("DELETE /quizzes/:id user:", req.user.user_id, "id:", req.params.id); // TEMP
    const id = req.params.id;
    const { rowCount } = await pool.query(
      `delete from quizzes where quiz_id=$1 and creator_id=$2`,
      [id, req.user.user_id]
    );
    if (!rowCount) return res.status(404).json({ error: "Quiz not found" });
    const io = req.app.get("io");
    if (io) io.emit("quiz:changed", { type: "deleted", id });
    return res.status(204).end();
  } catch (e) {
    console.error("DELETE /quizzes/:id error:", e);
    return res.status(500).json({ error: "Internal server error" });
  }
});

module.exports = router;
