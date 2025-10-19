// routes/admin.js
const express = require("express");
const router = express.Router();
const pool = require("../db/db"); // Your existing pool setup

const USER_ROLE_ENUM = ["Kid", "Student", "Guardian"];

function validateRole(role) {
  return USER_ROLE_ENUM.includes(role);
}

// GET /admin/users - paginated, with search
router.get("/users", async (req, res) => {
  try {
    const { q = "", offset = 0, limit = 40 } = req.query;
    // Case-insensitive search by name or email
    const search = "%" + q.toLowerCase() + "%";
    const rows = await pool.query(
      `
      SELECT user_id, name, email, role, guardian_id, grade, created_at, updated_at
      FROM users
      WHERE LOWER(name) LIKE $1 OR LOWER(email) LIKE $1
      ORDER BY created_at DESC
      OFFSET $2 LIMIT $3
      `,
      [search, offset, limit]
    );
    res.json(rows.rows);
  } catch (e) {
    res.status(500).json({ error: "Error fetching users" });
  }
});

// PATCH /admin/users/:id/role - update user role
router.patch("/users/:id/role", express.json(), async (req, res) => {
  try {
    const { role } = req.body;
    const userId = req.params.id;
    if (!validateRole(role)) {
      return res.status(400).json({ error: "Role must be Kid, Student, or Guardian" });
    }
    const result = await pool.query(
      `
      UPDATE users SET role = $1, updated_at = NOW()
      WHERE user_id = $2
      RETURNING user_id, role, updated_at
      `,
      [role, userId]
    );
    if (result.rowCount === 0) {
      return res.status(404).json({ error: "User not found" });
    }
    res.json(result.rows[0]);
  } catch (e) {
    res.status(500).json({ error: "Error updating role" });
  }
});

// DELETE /admin/users/:id - remove user with safety check
router.delete("/users/:id", async (req, res) => {
  try {
    const userId = req.params.id;
    // Safety: block deleting guardians with dependents
    const depCheck = await pool.query(
      "SELECT COUNT(*) FROM users WHERE guardian_id = $1",
      [userId]
    );
    if (depCheck.rows[0].count !== "0") {
      return res.status(409).json({ error: "Cannot delete guardian with dependents" });
    }
    const result = await pool.query(
      "DELETE FROM users WHERE user_id = $1 RETURNING user_id",
      [userId]
    );
    if (result.rowCount === 0) {
      return res.status(404).json({ error: "User not found" });
    }
    res.json({ deleted: true, userId });
  } catch (e) {
    res.status(500).json({ error: "Error deleting user" });
  }
});

module.exports = router;
