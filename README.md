# Iqra — Flashcard App (AOOP)

A desktop flashcard application built in JavaFX, with a Node.js / Socket.IO backend and PostgreSQL storage. (Also referred to as the AOOP flashcard project.)

Goals: multi-role login, flashcard CRUD, quiz engine, real-time sync (Socket.IO/Node.js), PostgreSQL storage.

## Tech stack

- **Desktop app:** Java 17, JavaFX 17.0.6 (controls + FXML), Maven, `org.json`, JUnit 5.10.2
- **Backend (`server-node/`):** Node.js, Express 5, Socket.IO 4, PostgreSQL (`pg`), bcrypt, dotenv

## Structure

```
.
├── pom.xml                 # Maven: javafx-controls/fxml 17.0.6, json, junit 5.10.2
├── src/main/java/com/example/flashcard/
│   ├── HelloApplication.java   # Main class: com.example.flashcard.HelloApplication
│   ├── ApiClient.java
│   └── *Controller.java        # Flashdeck, achievement, and other UI controllers
├── server-node/
│   ├── index.js            # Express + Socket.IO server entry point
│   ├── package.json
│   ├── routes/
│   │   └── auth.js
│   ├── db/
│   │   └── schema.sql
│   └── test-db.js
└── README.md
```

## How to run it

### Desktop app

Requires JDK 17 and Maven (the Maven wrapper `mvnw` is included):

```bash
./mvnw clean javafx:run
```

### Backend

```bash
cd server-node
npm install
node index.js
```

Set up PostgreSQL with `server-node/db/schema.sql` first, and configure the database connection with a `.env` file in `server-node/` (see `server-node/index.js` and `server-node/db/` for the expected setup).

## Repository

https://github.com/Raad0-0/AOOP
