// server-node/routes/notes.js
const express = require('express');
const pool = require('../db/db');
const jwt = require('jsonwebtoken');
const router = express.Router();

const JWT_SECRET = process.env.JWT_SECRET || 'dev-secret';

function requireAuth(req, res, next) {
  const hdr = req.headers.authorization || '';
  const [, token] = hdr.split(' ');
  if (!token) return res.status(401).json({ error: 'Missing token' });
  try {
    req.user = jwt.verify(token, JWT_SECRET);
    return next();
  } catch {
    return res.status(401).json({ error: 'Invalid or expired token' });
  }
}

// Normalize strings: trim; convert empty -> null
function norm(v) {
  if (typeof v !== 'string') return v;
  const t = v.trim();
  return t.length ? t : null;
}

// Validate/normalize visibility to enum values: private/shared
function normVis(v) {
  return v === 'shared' ? 'shared' : 'private';
}

// Create note
router.post('/', requireAuth, async (req, res) => {
  const { sub: user_id } = req.user || {};
  const text = norm(req.body?.text_content ?? null);
  const media = norm(req.body?.media_url ?? null);
  const visibility = normVis(req.body?.visibility ?? 'private');

  if (!text && !media) {
    return res.status(400).json({ error: 'Either text_content or media_url is required' });
  }

  try {
    const { rows } = await pool.query(
      `INSERT INTO notes (creator_id, text_content, media_url, visibility)
       VALUES ($1, $2, $3, $4)
       RETURNING note_id, creator_id, text_content, media_url, visibility, created_at, updated_at`,
      [user_id, text, media, visibility]
    );
    return res.status(201).json(rows[0]);
  } catch (err) {
    console.error('POST /notes error:', err);
    return res.status(500).json({ error: 'Internal server error' });
  }
});

// List my notes
router.get('/', requireAuth, async (req, res) => {
  const { sub: user_id } = req.user || {};
  try {
    const { rows } = await pool.query(
      `SELECT note_id, creator_id, text_content, media_url, visibility, created_at, updated_at
       FROM notes
       WHERE creator_id = $1
       ORDER BY created_at DESC`,
      [user_id]
    );
    return res.json(rows);
  } catch (err) {
    console.error('GET /notes error:', err);
    return res.status(500).json({ error: 'Internal server error' });
  }
});

// Shared notes feed
router.get('/shared', async (_req, res) => {
  try {
    const { rows } = await pool.query(
      `SELECT note_id, creator_id, text_content, media_url, visibility, created_at, updated_at
       FROM notes
       WHERE visibility = 'shared'
       ORDER BY created_at DESC`
    );
    return res.json(rows);
  } catch (err) {
    console.error('GET /notes/shared error:', err);
    return res.status(500).json({ error: 'Internal server error' });
  }
});

// Update note
router.put('/:id', requireAuth, async (req, res) => {
  const { sub: user_id } = req.user || {};
  const id = Number.isFinite(+req.params.id) ? +req.params.id : 0;
  if (!id) return res.status(400).json({ error: 'Invalid id' });

  const textU = norm(req.body?.text_content ?? null);
  const mediaU = norm(req.body?.media_url ?? null);
  const rawVis = req.body?.visibility ?? null;
  const visU = rawVis == null ? null : normVis(rawVis);

  try {
    const cur = await pool.query(`SELECT creator_id FROM notes WHERE note_id = $1`, [id]);
    if (!cur.rowCount) return res.status(404).json({ error: 'Note not found' });
    if (cur.rows[0].creator_id !== user_id) return res.status(403).json({ error: 'Not allowed' });
    if (textU === null && mediaU === null && visU === null) {
      return res.status(400).json({ error: 'No fields to update' });
    }

    const { rows } = await pool.query(
      `UPDATE notes
         SET text_content = COALESCE($1, text_content),
             media_url    = COALESCE($2, media_url),
             visibility   = COALESCE($3, visibility),
             updated_at   = NOW()
       WHERE note_id = $4
       RETURNING note_id, creator_id, text_content, media_url, visibility, created_at, updated_at`,
      [textU, mediaU, visU, id]
    );
    return res.json(rows[0]);
  } catch (err) {
    console.error('PUT /notes/:id error:', err);
    return res.status(500).json({ error: 'Internal server error' });
  }
});

// Delete note
router.delete('/:id', requireAuth, async (req, res) => {
  const { sub: user_id } = req.user || {};
  const id = Number.isFinite(+req.params.id) ? +req.params.id : 0;
  if (!id) return res.status(400).json({ error: 'Invalid id' });

  try {
    const cur = await pool.query(`SELECT creator_id FROM notes WHERE note_id = $1`, [id]);
    if (!cur.rowCount) return res.status(404).json({ error: 'Note not found' });
    if (cur.rows[0].creator_id !== user_id) return res.status(403).json({ error: 'Not allowed' });

    await pool.query(`DELETE FROM notes WHERE note_id = $1`, [id]);
    return res.status(204).send();
  } catch (err) {
    console.error('DELETE /notes/:id error:', err);
    return res.status(500).json({ error: 'Internal server error' });
  }
});

module.exports = router;
