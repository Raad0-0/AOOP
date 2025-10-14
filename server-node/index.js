require("dotenv").config();
const express = require("express");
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

app.use("/kids", require("./routes/kids-decks"));


// health
app.get("/health", (_req, res) => res.send("Backend is up and running"));


// socket.io
io.on("connection", (socket) => {

  console.log("connected:", socket.id);

  socket.on("disconnect", () => {
      console.log("socket disconnected:", socket.id);
    });
});

// 404
app.use((_req, res) => res.status(404).json({ error: "Not found" }));

const PORT = process.env.PORT || 3000;
server.listen(PORT, () => console.log(`Server listening on http://localhost:${PORT}`));
