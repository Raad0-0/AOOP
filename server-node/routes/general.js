// server-node/routes/general.js
const express = require('express');
const jwt = require('jsonwebtoken');
const pool = require('../db/db');

const router = express.Router();
const JWT_SECRET = process.env.JWT_SECRET || 'dev-secret';

function requireAuth(req, res, next) {
  const hdr = req.headers.authorization || '';
  const [, token] = hdr.split(' ');
  if (!token) return res.status(401).json({ error: 'Missing token' });
  try { req.user = jwt.verify(token, JWT_SECRET); return next(); }
  catch { return res.status(401).json({ error: 'Invalid or expired token' }); }
}

// Header KPIs: active_spaces, pending_quizzes, unread_messages
router.get('/dashboard/kpis', requireAuth, async (req, res) => {
  const { sub: user_id } = req.user || {};
  try {
    // Spaces proxy = count of user's decks
    const spaces = await pool.query(`SELECT COUNT(*)::int c FROM decks WHERE owner_id=$1`, [user_id]);

    // Pending quizzes proxy = quizzes created by user in last 14 days
    const pending = await pool.query(
      `SELECT COUNT(*)::int c FROM quizzes WHERE creator_id=$1 AND created_at >= NOW() - INTERVAL '14 days'`,
      [user_id]
    );

    // Unread messages = messages to conversations the user participates in (read_at is NULL)
    const unread = await pool.query(
      `SELECT COUNT(*)::int c
       FROM messages m
       JOIN conversation_participants p ON p.conversation_id = m.conversation_id
       WHERE p.user_id=$1 AND m.sender_id <> $1 AND m.read_at IS NULL`,
      [user_id]
    );

    res.json({
      active_spaces: spaces.rows[0].c,
      pending_quizzes: pending.rows[0].c,
      unread_messages: unread.rows[0].c
    });
  } catch (e) {
    console.error('General KPIs error:', e);
    res.status(500).json({ error: 'Failed to load KPIs' });
  }
});

// Collaborative spaces: latest 6 “spaces” proxy from user's decks + recent quizzes
router.get('/dashboard/spaces', requireAuth, async (req, res) => {
  const { sub: user_id } = req.user || {};
  try {
    const decks = await pool.query(
      `SELECT deck_id, name, subject, description,
              COALESCE(updated_at, created_at) AS updated_at
       FROM decks
       WHERE owner_id=$1
       ORDER BY COALESCE(updated_at, created_at) DESC
       LIMIT 6`,
      [user_id]
    );

    const quizzes = await pool.query(
      `SELECT quiz_id, title, description,
              COALESCE(updated_at, created_at) AS updated_at
       FROM quizzes
       WHERE creator_id=$1
       ORDER BY COALESCE(updated_at, created_at) DESC
       LIMIT 6`,
      [user_id]
    );

    res.json({
      decks: decks.rows,
      quizzes: quizzes.rows
    });
  } catch (e) {
    console.error('Spaces error:', e);
    res.status(500).json({ error: 'Failed to load spaces' });
  }
});

// Recent activity (optional)
router.get('/dashboard/activity', requireAuth, async (req, res) => {
  const { sub: user_id } = req.user || {};
  try {
    const { rows } = await pool.query(
      `
      WITH my_notes AS (
        SELECT 'Note' AS entity, LEFT(COALESCE(text_content,''),80) AS target, COALESCE(updated_at, created_at) AS at
        FROM notes WHERE creator_id = $1
      ),
      my_decks AS (
        SELECT 'Deck' AS entity, name  AS target, COALESCE(updated_at, created_at) AS at
        FROM decks WHERE owner_id = $1
      ),
      my_quizzes AS (
        SELECT 'Quiz' AS entity, title AS target, COALESCE(updated_at, created_at) AS at
        FROM quizzes WHERE creator_id = $1
      ),
      my_msgs AS (
        SELECT 'Message' AS entity, LEFT(message_text,80) AS target, sent_at AS at
        FROM messages m
        JOIN conversation_participants p ON p.conversation_id=m.conversation_id
        WHERE p.user_id=$1
      ),
      all_events AS (
        SELECT entity, target, at FROM my_notes
        UNION ALL SELECT entity, target, at FROM my_decks
        UNION ALL SELECT entity, target, at FROM my_quizzes
        UNION ALL SELECT entity, target, at FROM my_msgs
      )
      SELECT entity, target,
             to_char(at AT TIME ZONE 'UTC','YYYY-MM-DD HH24:MI') || ' UTC' AS "when"
      FROM all_events
      ORDER BY at DESC
      LIMIT 10
      `,
      [user_id]
    );
    res.json(rows);
  } catch (e) {
    console.error('Activity error:', e);
    res.status(500).json({ error: 'Failed to load activity' });
  }
});

module.exports = router;
