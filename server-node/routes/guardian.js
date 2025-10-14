// server-node/routes/guardian.js
const express = require('express');
const jwt = require('jsonwebtoken');
const pool = require('../db/db');

const router = express.Router();
const JWT_SECRET = process.env.JWT_SECRET || 'dev-secret';

// Reuse your lightweight auth pattern
function requireAuth(req, res, next) {
  const hdr = req.headers.authorization || '';
  const [, token] = hdr.split(' ');
  if (!token) return res.status(401).json({ error: 'Missing token' });
  try { req.user = jwt.verify(token, JWT_SECRET); return next(); }
  catch { return res.status(401).json({ error: 'Invalid or expired token' }); }
}

// 1) KPIs: global totals (per requirement)
router.get('/dashboard/kpis', requireAuth, async (_req, res) => {
  try {
    const [n, d, q] = await Promise.all([
      pool.query('SELECT COUNT(*)::int AS c FROM notes'),
      pool.query('SELECT COUNT(*)::int AS c FROM decks'),
      pool.query('SELECT COUNT(*)::int AS c FROM quizzes'),
    ]);
    res.json({ notes_total: n.rows[0].c, decks_total: d.rows[0].c, quizzes_total: q.rows[0].c });
  } catch (e) {
    console.error('KPIs error:', e);
    res.status(500).json({ error: 'Failed to load KPIs' });
  }
});

// 2) Recents: this user’s notes, decks, quizzes (2 each)
router.get('/dashboard/recents', requireAuth, async (req, res) => {
  const { sub: user_id } = req.user || {};
  try {
    const [notes, decks, quizzes] = await Promise.all([
      pool.query(
        `SELECT note_id,
                LEFT(COALESCE(text_content,''), 120) AS preview,
                media_url,
                created_at,
                COALESCE(updated_at, created_at) AS updated_at
         FROM notes
         WHERE creator_id = $1
         ORDER BY COALESCE(updated_at, created_at) DESC
         LIMIT 2`,
        [user_id]
      ),
      pool.query(
        `SELECT deck_id,
                name,
                subject,
                description,
                owner_id,
                created_at,
                COALESCE(updated_at, created_at) AS updated_at
         FROM decks
         WHERE owner_id = $1
         ORDER BY COALESCE(updated_at, created_at) DESC
         LIMIT 2`,
        [user_id]
      ),
      pool.query(
        `SELECT quiz_id,
                title,
                description,
                creator_id,
                created_at,
                COALESCE(updated_at, created_at) AS updated_at
         FROM quizzes
         WHERE creator_id = $1
         ORDER BY COALESCE(updated_at, created_at) DESC
         LIMIT 2`,
        [user_id]
      ),
    ]);

    res.json({
      notes: notes.rows,
      decks: decks.rows,
      quizzes: quizzes.rows,
    });
  } catch (e) {
    console.error('Recents error:', e);
    res.status(500).json({ error: 'Failed to load recents' });
  }
});

module.exports = router;
