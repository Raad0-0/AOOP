require("dotenv").config();
const express = require("express");
const cookieParser = require("cookie-parser");
const http = require("http");
const { Server } = require("socket.io");
const pool = require("./db/db"); // ensures DB config loads


const app = express();
const server = http.createServer(app);

const io = new Server(server, {
  pingInterval: 20000,
  pingTimeout: 30000
});
app.set("io", io);

app.use(express.json());
app.use(cookieParser());

// routes
//auth
app.use("/auth", require("./routes/auth"));

//decks
app.use("/decks", require("./routes/decks"));
app.use("/", require("./routes/flashcards"));   // /decks/:id/flashcards and /flashcards/:id

//notes
app.use("/notes", require("./routes/notes"));

//Quizzes
app.use("/quizzes", require("./routes/quizzes"));
app.use("/", require("./routes/quiz-questions"));    // /quizzes/:id/questions and /quiz-questions/:id

//Guardian Dash
app.use("/guardian", require("./routes/guardian"));
//general dash
app.use("/general", require("./routes/general"));
//messenger
app.use("/messages", require("./routes/messages"));

app.use("/kids", require("./routes/kids-decks"));

app.use("/achievements", require("./routes/achievements"));


// Public admin auth (login/logout)
const adminAuthRouter = require("./routes/admin-auth");
app.use("/admin/auth", adminAuthRouter);

// Protected admin routes (to be added next)
const requireAdmin = require("./middleware/requireAdmin");
const adminRouter = require("./routes/admin"); // you will create this next
app.use("/admin", requireAdmin, adminRouter);



// health
app.get("/health", (_req, res) => res.send("Backend is up and running"));

// socket.io
io.on("connection", (socket) => {
  console.log("connected:", socket.id);

  //notes sharing
  socket.on("notes:joinShared", () => {
      socket.join("notes:shared");
      // optional ack: socket.emit("notes:joinedShared");
    });
    socket.on("notes:leaveShared", () => {
      socket.leave("notes:shared");
    });

  // Messaging rooms
  socket.on("conv:join", (conversationId) => {
    if (conversationId) socket.join(`conv:${conversationId}`);
  });
  socket.on("conv:leave", (conversationId) => {
    if (conversationId) socket.leave(`conv:${conversationId}`);
  });

  socket.on("disconnect", () => {
    console.log("socket disconnected:", socket.id);
  });
});

// 404
app.use((_req, res) => res.status(404).json({ error: "Not found" }));

const PORT = process.env.PORT || 3000;
server.listen(PORT, () => console.log(`Server listening on http://localhost:${PORT}`));
