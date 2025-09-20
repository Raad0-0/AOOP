require("dotenv").config();
const express = require("express");
const http = require("http");
const { Server } = require("socket.io");
const pool = require("./db/db"); // connect to the database

const app = express();
const server = http.createServer(app);
const io = new Server(server);

app.use(express.json()); //for parshing JSON request bodies

// import auth routes
const authRoutes = require("./routes/auth");
app.use("/auth", authRoutes);

//simple health check route
app.get("/health", (req, res) => {
  res.send("Backend is up and running");
});

//Socket.IO event handlers
io.on("connection", (socket) => {
    console.log("a user connected: "+socket.id);

    socket.on("disconnect", ()=>{
        console.log("user disconnected: "+socket.id);
    });
});

app.use((req, res) => res.status(404).json({ error: "Not found" }));

//start server
const PORT = process.env.PORT || 3000;
server.listen( PORT, ()=> {
    console.log(`Server is listening on port ${PORT}`);
});