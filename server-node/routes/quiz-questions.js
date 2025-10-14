const express = require("express");
const router = express.Router();
const pool = require("../db/db");
const jwt = require("jsonwebtoken");
const JWT_SECRET = process.env.JWT_SECRET || "dev-secret";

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

async function ownsQuiz(userId, quizId) {
  const r = await pool.query(`select 1 from quizzes where quiz_id=$1 and creator_id=$2`, [quizId, userId]);
  return r.rowCount > 0;
}
async function ownsQuestion(userId, qid) {
  const r = await pool.query(
    `select 1
       from quiz_questions qq
       join quizzes q on q.quiz_id = qq.quiz_id
      where qq.question_id=$1 and q.creator_id=$2`,
    [qid, userId]
  );
  return r.rowCount > 0;
}

// GET /quizzes/:id/questions
router.get("/quizzes/:id/questions", requireAuth, async (req, res) => {
  try {
    const quizId = req.params.id;
    if (!(await ownsQuiz(req.user.user_id, quizId))) return res.status(404).json({ error: "Quiz not found" });

    const { rows } = await pool.query(
      `select question_id as id,
              quiz_id as "quizId",
              question,
              question_media_url as "questionMediaUrl",
              choices,
              correct_index as "correctIndex",
              updated_at as "updatedAt"
         from quiz_questions
        where quiz_id=$1
        order by updated_at desc`,
      [quizId]
    );
    return res.json(rows);
  } catch (e) {
    console.error("GET /quizzes/:id/questions error:", e);
    return res.status(500).json({ error: "Internal server error" });
  }
});

// Public read for taking: GET /quizzes/:id/questions/view
router.get("/quizzes/:id/questions/view", requireAuth, async (req, res) => {
  try {
    const quizId = req.params.id;

    // Ensure quiz exists; if you add published/audience later, enforce it here.
    const exists = await pool.query(`select 1 from quizzes where quiz_id=$1`, [quizId]);
    if (!exists.rowCount) return res.status(404).json({ error: "Quiz not found" });

    const { rows } = await pool.query(
      `select question_id as id,
              quiz_id as "quizId",
              question,
              question_media_url as "questionMediaUrl",
              choices,
              correct_index as "correctIndex",
              updated_at as "updatedAt"
         from quiz_questions
        where quiz_id=$1
        order by updated_at desc`,
      [quizId]
    );
    return res.json(rows);
  } catch (e) {
    console.error("GET /quizzes/:id/questions/view error:", e);
    return res.status(500).json({ error: "Internal server error" });
  }
});


// POST /quizzes/:id/questions  (MCQ-only)
router.post("/quizzes/:id/questions", requireAuth, express.json(), async (req, res) => {
  try {
    const quizId = req.params.id;
    if (!(await ownsQuiz(req.user.user_id, quizId))) return res.status(404).json({ error: "Quiz not found" });

    const {
      question, questionMediaUrl = null,
      choices = null, correct_index = null, correctIndex = null
    } = req.body || {};

    const ci = Number.isInteger(correctIndex) ? correctIndex
             : (Number.isInteger(correct_index) ? correct_index : null);

    const hasPrompt = !!(question || questionMediaUrl);
    const hasChoices = Array.isArray(choices) && choices.length >= 2 && choices.length <= 8;
    const indexOk = Number.isInteger(ci) && hasChoices && ci >= 0 && ci < choices.length;

    if (!hasPrompt || !hasChoices || !indexOk) {
      return res.status(400).json({ error: "Require prompt and choices (2..8) with valid correct_index" });
    }

    const { rows } = await pool.query(
      `insert into quiz_questions
          (quiz_id, question, question_media_url, choices, correct_index)
       values ($1,$2,$3,$4,$5)
       returning question_id as id,
                 quiz_id as "quizId",
                 question,
                 question_media_url as "questionMediaUrl",
                 choices,
                 correct_index      as "correctIndex",
                 updated_at         as "updatedAt"`,
      [quizId, question || null, questionMediaUrl, JSON.stringify(choices), ci]
    );
    const q = rows[0];

    const io = req.app.get("io");
    if (io) io.emit("question:changed", { type: "created", question: q });

    return res.status(201).json(q);
  } catch (e) {
    console.error("POST /quizzes/:id/questions error:", e);
    return res.status(500).json({ error: "Internal server error" });
  }
});

// PATCH /quiz-questions/:id  (MCQ-only)
router.patch("/quiz-questions/:id", requireAuth, express.json(), async (req, res) => {
  try {
    const id = req.params.id;
    if (!(await ownsQuestion(req.user.user_id, id))) return res.status(404).json({ error: "Question not found" });

    const {
      question, questionMediaUrl,
      choices = undefined, correct_index = undefined, correctIndex = undefined
    } = req.body || {};
    const ci = (correctIndex !== undefined) ? correctIndex : correct_index;

    if (Array.isArray(choices) && (choices.length < 2 || choices.length > 8)) {
      return res.status(400).json({ error: "choices must have 2..8 items" });
    }
    if (Array.isArray(choices) && Number.isInteger(ci) && (ci < 0 || ci >= choices.length)) {
      return res.status(400).json({ error: "correct_index out of range for provided choices" });
    }

    const rawChoices = (choices === undefined) ? null : JSON.stringify(choices);
    const setChoices =
      choices === undefined
        ? "choices"              // leave unchanged
        : "to_jsonb($4::json)";  // replace with provided array

    const sql = `
      update quiz_questions
         set question           = coalesce($2, question),
             question_media_url = coalesce($3, question_media_url),
             choices            = ${setChoices},
             correct_index      = COALESCE($5, correct_index),
             updated_at         = now()
       where question_id = $1
     returning question_id as id,
               quiz_id as "quizId",
               question, question_media_url as "questionMediaUrl",
               choices,  correct_index      as "correctIndex",
               updated_at as "updatedAt"
    `;

    const params = [
      id,
      question ?? null,
      questionMediaUrl ?? null,
      rawChoices,                             // only used when replacing choices
      ci === undefined ? null : ci
    ];

    const { rows } = await pool.query(sql, params);
    if (!rows.length) return res.status(404).json({ error: "Question not found" });

    const q = rows[0];

    const io = req.app.get("io");
    if (io) io.emit("question:changed", { type: "updated", question: q });

    return res.json(q);
  } catch (e) {
    console.error("PATCH /quiz-questions/:id error:", e);
    return res.status(500).json({ error: "Internal server error" });
  }
});

// DELETE /quiz-questions/:id
router.delete("/quiz-questions/:id", requireAuth, async (req, res) => {
  try {
    const id = req.params.id;
    if (!(await ownsQuestion(req.user.user_id, id))) return res.status(404).json({ error: "Question not found" });

    const prev = await pool.query(`select quiz_id from quiz_questions where question_id=$1`, [id]);
    const quizId = prev.rows[0]?.quiz_id;

    const { rowCount } = await pool.query(`delete from quiz_questions where question_id=$1`, [id]);
    if (!rowCount) return res.status(404).json({ error: "Question not found" });

    const io = req.app.get("io");
    if (io) io.emit("question:changed", { type: "deleted", id, quizId: String(quizId) });

    return res.status(204).end();
  } catch (e) {
    console.error("DELETE /quiz-questions/:id error:", e);
    return res.status(500).json({ error: "Internal server error" });
  }
});

module.exports = router;
