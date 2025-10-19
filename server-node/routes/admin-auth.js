// routes/admin-auth.js
const express = require("express");
const router = express.Router();
const jwt = require("jsonwebtoken");
const bcrypt = require("bcrypt"); // or: const argon2 = require("argon2");

const {
  ADMIN_EMAIL,
  ADMIN_PASSWORD_HASH,
  ADMIN_JWT_SECRET = "change-this-admin-secret",
  ADMIN_SESSION_TTL_MIN = "60", // minutes
  NODE_ENV = "development",
} = process.env;

function assertEnv() {
  if (!ADMIN_EMAIL || !ADMIN_PASSWORD_HASH) {
    console.error("[admin-auth] Missing ADMIN_EMAIL or ADMIN_PASSWORD_HASH");
    // Fail fast so you don't expose a half-secured admin surface
    throw new Error("Admin credentials not configured");
  }
}
assertEnv();

router.post("/login", express.json(), async (req, res) => {
  try {
    const { email, password } = req.body || {};
    if (!email || !password) {
      return res.status(400).json({ error: "Email and password are required" });
    }

    // Compare email case-insensitively
    if (email.toLowerCase() !== ADMIN_EMAIL.toLowerCase()) {
      // Generic error to avoid leaking which field failed
      return res.status(401).json({ error: "Invalid credentials" });
    }

    // Verify password against stored hash
    const ok = await bcrypt.compare(password, ADMIN_PASSWORD_HASH);
    // If using argon2 instead: const ok = await argon2.verify(ADMIN_PASSWORD_HASH, password);
    if (!ok) {
      return res.status(401).json({ error: "Invalid credentials" });
    }

    // Create admin-scoped token
    const ttlMinutes = parseInt(ADMIN_SESSION_TTL_MIN, 10) || 60;
    const token = jwt.sign(
      { isAdmin: true, typ: "admin" },
      ADMIN_JWT_SECRET,
      { expiresIn: `${ttlMinutes}m` }
    );

    // Set secure, httpOnly cookie
    res.cookie("admin_session", token, {
      httpOnly: true,
      secure: NODE_ENV !== "development",
      sameSite: "strict",
      maxAge: ttlMinutes * 60 * 1000,
      path: "/", // or "/admin" if you want to scope it
    });

    return res.json({
      token,
      user: {
        email: ADMIN_EMAIL,
        role: "Admin"
      }
    });

  } catch (e) {
    console.error("POST /admin/auth/login error:", e);
    return res.status(500).json({ error: "Internal server error" });
  }
});

router.post("/logout", (req, res) => {
  res.clearCookie("admin_session", { path: "/" });
  return res.json({ ok: true });
});

module.exports = router;
