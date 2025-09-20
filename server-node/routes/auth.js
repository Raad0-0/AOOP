const express = require("express");
const bcrypt = require("bcryptjs");
const pool = require("../db/db");

const router = express.Router();

// Utility: basic email validation
const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

// POST /auth/signup
router.post("/signup", async (req, res) => {
  try {
    let { name, email, password, confirmPassword, role } = req.body || {};

    // Normalize inputs
    name = (name || "").trim();
    email = (email || "").trim().toLowerCase();
    role = (role || "").trim();

    // Validation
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

    // Map UI role to database enum (if needed)
    const roleMap = {
      "Kid": "Kid",
      "Student": "Student",
      "Guardian": "Guardian"
    };
    const dbRole = roleMap[role.toLowerCase()] || role;

    // Hash password
    const hashedPassword = await bcrypt.hash(password, 10);

    // Insert user
    const insertSql = `
      INSERT INTO users (name, email, password_hash, role)
      VALUES ($1, $2, $3, $4)
      RETURNING user_id, name, email, role
    `;
    const { rows } = await pool.query(insertSql, [name, email, hashedPassword, dbRole]);

    return res.status(201).json({ user: rows[0] });

  } catch (err) {
    if (err.code === "23505") {
      // Unique constraint violation (duplicate email)
      return res.status(409).json({ error: "Email already in use" });
    }

    console.error("Signup error:", err);
    return res.status(500).json({ error: "Internal server error" });
  }
});

// POST /auth/login
router.post("/login", async (req, res) => {
  try {
    let { email, password } = req.body || {};
    email = (email || "").trim().toLowerCase();

    if (!email || !password) {
      return res.status(400).json({ error: "Missing email or password" });
    }

    // Find user by email
    const { rows } = await pool.query(
      `SELECT user_id, name, email, role, password_hash FROM users WHERE email = $1`,
      [email]
    );

    if (rows.length === 0) {
      return res.status(400).json({ error: "Invalid credentials" });
    }

    const user = rows[0];

    // Verify password
    const match = await bcrypt.compare(password, user.password_hash);
    if (!match) {
      return res.status(400).json({ error: "Invalid credentials" });
    }

    // Return user info (no password hash)
    return res.json({
      user_id: user.user_id,
      name: user.name,
      email: user.email,
      role: user.role
    });

  } catch (err) {
    console.error("Login error:", err);
    return res.status(500).json({ error: "Internal server error" });
  }
});

// --- Forgot Password: Step 1 - Check if email exists ---
router.post("/check-email", async (req, res) => {
  try {
    let { email } = req.body || {};
    email = (email || "").trim().toLowerCase();

    if (!email) {
      return res.status(400).json({ error: "Email is required" });
    }

    const { rows } = await pool.query(
      "SELECT 1 FROM users WHERE email = $1 LIMIT 1",
      [email]
    );

    // Do not leak account existence in production; for this flow we return exists
    const exists = rows.length > 0;
    return res.json({ exists });
  } catch (err) {
    console.error("check-email error:", err);
    return res.status(500).json({ error: "Internal server error" });
  }
});

// --- Forgot Password: Step 2 - Reset password directly (no token) ---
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

    // Verify user exists
    const userRes = await pool.query(
      "SELECT user_id FROM users WHERE email = $1",
      [email]
    );
    if (userRes.rows.length === 0) {
      return res.status(404).json({ error: "Email not found" });
    }

    // Hash with bcryptjs (same as signup)
    const hashed = await bcrypt.hash(newPassword, 10);

    await pool.query(
      "UPDATE users SET password_hash = $1, updated_at = CURRENT_TIMESTAMP WHERE user_id = $2",
      [hashed, userRes.rows[0].user_id]
    );

    return res.json({ message: "Password reset successful" });
  } catch (err) {
    console.error("reset-password-direct error:", err);
    return res.status(500).json({ error: "Internal server error" });
  }
});



module.exports = router;
