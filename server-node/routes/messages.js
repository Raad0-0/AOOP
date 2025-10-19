// routes/messages.js
const express = require("express");
const router = express.Router();
const pool = require("../db/db");
const jwt = require("jsonwebtoken");
const JWT_SECRET = process.env.JWT_SECRET || "dev-secret";

/* Auth */
function requireAuth(req,res,next){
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

/* Utility: is member of conversation */
async function isMember(uid, cid) {
  const r = await pool.query(
    `select 1 from conversation_participants where conversation_id=$1 and user_id=$2`,
    [cid, uid]
  );
  return r.rowCount > 0;
}

/* 1) Search users by email (partial) */
router.get("/users/search-email", requireAuth, async (req,res)=>{
  try{
    const q = (req.query.q || "").trim().toLowerCase();
    if (!q || q.length < 2) return res.json([]);
    const { rows } = await pool.query(
      `select user_id as id,
              email,
              email as name
         from users
        where lower(email) like $1
        order by email asc
        limit 20`,
      [`%${q}%`]
    );
    res.json(rows);
  }catch(e){
    console.error("GET /messages/users/search-email", e);
    res.status(500).json({ error: "Internal server error" });
  }
});

/* 2) Open or create one-to-one conversation */
router.post("/conversations/one-to-one", requireAuth, express.json(), async (req,res)=>{
  const client = await pool.connect();
  try{
    const uid = req.user.user_id;
    const pid = parseInt((req.body?.peerId),10);
    if (!Number.isInteger(pid) || pid === uid) return res.status(400).json({ error: "Invalid peer" });

    await client.query("begin");

    // Find existing pair conversation (exactly these two users)
    const existing = await client.query(
      `
      select c.conversation_id as id
        from conversations c
        join conversation_participants p1 on p1.conversation_id=c.conversation_id and p1.user_id=$1
        join conversation_participants p2 on p2.conversation_id=c.conversation_id and p2.user_id=$2
      group by c.conversation_id
      having count(*)=2
      limit 1
      `,
      [uid, pid]
    );

    let convId;
    if (existing.rowCount) {
      convId = existing.rows[0].id;
    } else {
      const c = await client.query(
        `insert into conversations(title) values (null) returning conversation_id as id`
      );
      convId = c.rows[0].id;
      await client.query(
        `insert into conversation_participants(conversation_id,user_id) values ($1,$2),($1,$3)`,
        [convId, uid, pid]
      );
    }

    await client.query("commit");
    res.status(201).json({ id: convId });
  }catch(e){
    await client.query("rollback");
    console.error("POST /messages/conversations/one-to-one", e);
    res.status(500).json({ error: "Internal server error" });
  }finally{
    client.release();
  }
});

/* 3) List current user's conversations with last message + peer title + unread */
router.get("/conversations", requireAuth, async (req,res)=>{
  try{
    const uid = req.user.user_id;
    const { rows } = await pool.query(`
      with last_msg as (
        select distinct on (m.conversation_id)
               m.conversation_id, m.message_text, m.sent_at
        from messages m
        order by m.conversation_id, m.sent_at desc
      ),
      peer as (
        select cp.conversation_id,
               u.user_id,
               /* derive display label; adjust if you have first/last name columns */
               coalesce(nullif(trim(u.name || ' ' || u.email), ''), u.email) as label
        from conversation_participants cp
        join users u on u.user_id = cp.user_id
      ),
      unread as (
        select m.conversation_id, count(*)::int as unread_count
        from messages m
        where m.sender_id <> $1 and m.read_at is null
        group by m.conversation_id
      )
      select c.conversation_id as id,
             coalesce((
               select p.label from peer p
               where p.conversation_id = c.conversation_id
                 and p.user_id <> $1
               limit 1
             ), 'Conversation') as title,
             coalesce(l.message_text,'') as "lastText",
             coalesce(l.sent_at, c.created_at) as "lastAt",
             coalesce(u.unread_count, 0) as "unread"
      from conversations c
      join conversation_participants me
        on me.conversation_id = c.conversation_id and me.user_id = $1
      left join last_msg l on l.conversation_id = c.conversation_id
      left join unread u   on u.conversation_id = c.conversation_id
      order by "lastAt" desc
    `,[uid]);
    res.json(rows);
  }catch(e){
    console.error("GET /messages/conversations", e);
    res.status(500).json({ error: "Internal server error" });
  }
});


/* 4) List messages in a conversation */
router.get("/conversations/:id/messages", requireAuth, async (req,res)=>{
  try{
    const uid = req.user.user_id;
    const cid = parseInt(req.params.id,10);
    if (!Number.isInteger(cid)) return res.status(400).json({ error: "Invalid id" });
    if (!await isMember(uid, cid)) return res.status(403).json({ error: "Forbidden" });

    const after = req.query.after || null;
    const limit = Math.min(parseInt(req.query.limit||"50",10), 200);

    const { rows } = await pool.query(
      `select message_id as id,
              conversation_id as "conversationId",
              sender_id as "senderId",
              message_text as "text",
              sent_at as "sentAt",
              read_at as "readAt"
         from messages
        where conversation_id=$1
          and ($2::timestamptz is null or sent_at > $2::timestamptz)
        order by sent_at asc
        limit $3`,
      [cid, after, limit]
    );
    res.json(rows);
  }catch(e){
    console.error("GET /messages/conversations/:id/messages", e);
    res.status(500).json({ error: "Internal server error" });
  }
});

/* 5) Send a message (unchanged logic; kept here for completeness) */
router.post("/conversations/:id/messages", requireAuth, express.json(), async (req,res)=>{
  try{
    const uid = req.user.user_id;
    const cid = parseInt(req.params.id,10);
    if (!Number.isInteger(cid)) return res.status(400).json({ error: "Invalid id" });
    if (!await isMember(uid, cid)) return res.status(403).json({ error: "Forbidden" });

    const text = String(req.body?.text || "").trim();
    if (!text) return res.status(400).json({ error: "Empty message" });

    const { rows } = await pool.query(
      `insert into messages(conversation_id, sender_id, message_text)
       values ($1,$2,$3)
       returning message_id as id,
                 conversation_id as "conversationId",
                 sender_id as "senderId",
                 message_text as "text",
                 sent_at as "sentAt",
                 read_at as "readAt"`,
      [cid, uid, text]
    );
    const msg = rows[0];

    const io = req.app.get("io");
    if (io) io.to(`conv:${cid}`).emit("msg:new", msg);

    res.status(201).json(msg);
  }catch(e){
    console.error("POST /messages/conversations/:id/messages", e);
    res.status(500).json({ error: "Internal server error" });
  }
});


/* 6) Mark as read (optional) */
router.post("/conversations/:id/read", requireAuth, async (req,res)=>{
  try{
    const uid = req.user.user_id;
    const cid = parseInt(req.params.id,10);
    if (!Number.isInteger(cid)) return res.status(400).json({ error: "Invalid id" });
    if (!await isMember(uid, cid)) return res.status(403).json({ error: "Forbidden" });
    await pool.query(
      `update messages set read_at = now()
        where conversation_id=$1 and sender_id <> $2 and read_at is null`,
      [cid, uid]
    );
    res.json({ ok: true });
  }catch(e){
    console.error("POST /messages/conversations/:id/read", e);
    res.status(500).json({ error: "Internal server error" });
  }
});

module.exports = router;
