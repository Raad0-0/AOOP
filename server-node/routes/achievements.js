const express = require("express");
const router = express.Router();
const pool = require("../db/db");
const jwt = require("jsonwebtoken");
const JWT_SECRET = process.env.JWT_SECRET || "dev-secret";

// Middleware to require authentication via Bearer token
function requireAuth(req, res, next) {
  const hdr = req.headers.authorization || "";
  const [, token] = hdr.split(" ");
  if (!token) return res.status(401).json({ error: "Missing token" });
  try {
    const payload = jwt.verify(token, JWT_SECRET);
    req.user = { user_id: payload.sub, role: payload.role };
    next();
  } catch {
    res.status(401).json({ error: "Invalid or expired token" });
  }
}

// Create an achievement record for the logged-in user
router.post("/", requireAuth, async (req, res) => {
  const { type, description } = req.body;
  try {
    const { rows } = await pool.query(
      `INSERT INTO achievements (user_id, type, description)
       VALUES ($1, $2, $3)
       RETURNING achievement_id, type, description, earned_at`,
      [req.user.user_id, type, description]
    );
    res.status(201).json(rows[0]);
  } catch (error) {
    console.error("POST /achievements error:", error);
    res.status(500).json({ error: "Could not add achievement" });
  }
});

// Get all achievements for the logged-in user
router.get("/", requireAuth, async (req, res) => {
  try {
    const { rows } = await pool.query(
      `SELECT achievement_id, type, description, earned_at
       FROM achievements WHERE user_id = $1
       ORDER BY earned_at DESC`,
      [req.user.user_id]
    );
    res.json(rows);
  } catch (error) {
    console.error("GET /achievements error:", error);
    res.status(500).json({ error: "Could not load achievements" });
  }
});

// Create a learning progress record
router.post("/progress", requireAuth, async (req, res) => {
  const { activity_type, score = null, details = null } = req.body;
  try {
    const { rows } = await pool.query(
      `INSERT INTO learning_progress (user_id, activity_type, activity_date, score, details)
       VALUES ($1, $2, CURRENT_DATE, $3, $4)
       RETURNING progress_id, activity_type, activity_date, score, details`,
      [req.user.user_id, activity_type, score, details]
    );
    res.status(201).json(rows[0]);
  } catch (error) {
    console.error("POST /achievements/progress error:", error);
    res.status(500).json({ error: "Could not add progress" });
  }
});

// Get learning progress for user, optionally filtered by date
router.get("/progress", requireAuth, async (req, res) => {
  const { date } = req.query;
  try {
    let query = `SELECT progress_id, activity_type, activity_date, score, details
                 FROM learning_progress WHERE user_id = $1`;
    let params = [req.user.user_id];
    if (date) {
      query += ` AND activity_date = $2`;
      params.push(date);
    }
    query += ` ORDER BY activity_date DESC`;
    const { rows } = await pool.query(query, params);
    res.json(rows);
  } catch (error) {
    console.error("GET /achievements/progress error:", error);
    res.status(500).json({ error: "Could not load progress" });
  }
});

// Get summary info: total XP, today's XP, current streak (days with activity)
router.get("/summary", requireAuth, async (req, res) => {
  try {
    const totalXpQ = await pool.query(
      `SELECT COALESCE(SUM(score),0) AS total_xp FROM learning_progress WHERE user_id = $1`,
      [req.user.user_id]
    );
    const todayXpQ = await pool.query(
      `SELECT COALESCE(SUM(score),0) AS today_xp FROM learning_progress WHERE user_id = $1 AND activity_date = CURRENT_DATE`,
      [req.user.user_id]
    );
    const streakQ = await pool.query(`
      SELECT COUNT(*) AS streak FROM (
        SELECT DISTINCT activity_date FROM learning_progress
        WHERE user_id = $1 AND activity_date >= CURRENT_DATE - INTERVAL '30 days'
        ORDER BY activity_date DESC
      ) AS subquery
    `, [req.user.user_id]);

    res.json({
      total_xp: parseInt(totalXpQ.rows[0].total_xp) || 0,
      xp_today: parseInt(todayXpQ.rows[0].today_xp) || 0,
      streak: parseInt(streakQ.rows[0].streak) || 0
    });
  } catch (error) {
    console.error("GET /achievements/summary error:", error);
    res.status(500).json({ error: "Could not load summary" });
  }
});

module.exports = router;
