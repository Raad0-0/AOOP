const express = require("express");
const bcrypt = require("bcryptjs");
const jwt = require("jsonwebtoken");
const pool = require("../db/db");
require("dotenv").config();

const router = express.Router();
const JWT_SECRET = process.env.JWT_SECRET || "dev-secret";

// Utility: basic email validation
const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

// Helper to sign JWTs
function signToken(user) {
  return jwt.sign(
    { sub: user.user_id, role: user.role },
    JWT_SECRET,
    { expiresIn: "7d" }
  );
}

// Optional middleware for later: protect routes
function requireAuth(req, res, next) {
  const hdr = req.headers.authorization || "";
  const [, token] = hdr.split(" ");
  if (!token) return res.status(401).json({ error: "Missing token" });
  try {
    req.user = jwt.verify(token, JWT_SECRET);
    return next();
  } catch {
    return res.status(401).json({ error: "Invalid or expired token" });
  }
}

// POST /auth/signup
router.post("/signup", async (req, res) => {
  try {
    let { name, email, password, confirmPassword, role } = req.body || {};
    name = (name || "").trim();
    email = (email || "").trim().toLowerCase();
    role = (role || "").trim();

    if (!name || !email || !password || !role) {
      return res.status(400).json({ error: "Missing required fields" });
    }
    if (!emailRegex.test(email)) {
      return res.status(400).json({ error: "Invalid email format" });
    }
    if (password.length < 6) {
      return res.status(400).json({ error: "Password must be at least 6 characters" });
    }
    if (confirmPassword !== undefined && password !== confirmPassword) {
      return res.status(400).json({ error: "Passwords do not match" });
    }

    const allowed = ["Kid", "Student", "Guardian"];
    if (!allowed.includes(role)) {
      return res.status(400).json({ error: "Invalid role" });
    }

    const dup = await pool.query("SELECT 1 FROM users WHERE email = $1", [email]);
    if (dup.rowCount) {
      return res.status(409).json({ error: "Email already in use" });
    }

    const hashedPassword = await bcrypt.hash(password, 10);

    const insertSql = `
      INSERT INTO users (name, email, password_hash, role)
      VALUES ($1, $2, $3, $4)
      RETURNING user_id, name, email, role
    `;
    const { rows } = await pool.query(insertSql, [name, email, hashedPassword, role]);
    const user = rows[0];

    const token = signToken(user);

    return res.status(201).json({ token, user });
  } catch (err) {
    if (err.code === "23505") {
      return res.status(409).json({ error: "Email already in use" });
    }
    console.error("Signup error:", err);
    return res.status(500).json({ error: "Internal server error" });
  }
});

// POST /auth/login
router.post("/login", async (req, res) => {
  try {
    let { email, password, role } = req.body || {};
    email = (email || "").trim().toLowerCase();

    if (!email || !password) {
      return res.status(400).json({ error: "Missing email or password" });
    }

    const { rows } = await pool.query(
      `SELECT user_id, name, email, role, password_hash FROM users WHERE email = $1`,
      [email]
    );
    if (!rows.length) {
      return res.status(400).json({ error: "Invalid credentials" });
    }
    const user = rows[0];

    if (role && user.role !== role) {
      return res.status(403).json({ error: "Role mismatch" });
    }

    const match = await bcrypt.compare(password, user.password_hash);
    if (!match) {
      return res.status(400).json({ error: "Invalid credentials" });
    }

    const token = signToken(user);

    return res.json({
      token,
      user: {
        user_id: user.user_id,
        name: user.name,
        email: user.email,
        role: user.role
      }
    });
  } catch (err) {
    console.error("Login error:", err);
    return res.status(500).json({ error: "Internal server error" });
  }
});

// Forgot password helpers (no email send, direct reset for dev)
router.post("/check-email", async (req, res) => {
  try {
    let { email } = req.body || {};
    email = (email || "").trim().toLowerCase();

    if (!email) return res.status(400).json({ error: "Email is required" });

    const { rows } = await pool.query("SELECT 1 FROM users WHERE email = $1 LIMIT 1", [email]);
    return res.json({ exists: rows.length > 0 });
  } catch (err) {
    console.error("check-email error:", err);
    return res.status(500).json({ error: "Internal server error" });
  }
});

router.post("/reset-password", async (req, res) => {
  try {
    let { email, newPassword } = req.body || {};
    email = (email || "").trim().toLowerCase();

    if (!email || !newPassword) {
      return res.status(400).json({ error: "Email and new password are required" });
    }
    if (newPassword.length < 6) {
      return res.status(400).json({ error: "Password must be at least 6 characters" });
    }

    const userRes = await pool.query("SELECT user_id FROM users WHERE email = $1", [email]);
    if (!userRes.rows.length) {
      return res.status(404).json({ error: "Email not found" });
    }

    const hashed = await bcrypt.hash(newPassword, 10);
    await pool.query(
      "UPDATE users SET password_hash = $1, updated_at = CURRENT_TIMESTAMP WHERE user_id = $2",
      [hashed, userRes.rows[0].user_id]
    );

    return res.json({ message: "Password reset successful" });
  } catch (err) {
    console.error("reset-password error:", err);
    return res.status(500).json({ error: "Internal server error" });
  }
});

module.exports = router;
