// middleware/requireAdmin.js
const jwt = require("jsonwebtoken");

const { ADMIN_JWT_SECRET = "change-this-admin-secret" } = process.env;

module.exports = function requireAdmin(req, res, next) {
  try {
    const token = req.cookies?.admin_session
      || (req.headers.authorization?.startsWith("Bearer ")
          ? req.headers.authorization.slice(7)
          : null);

    if (!token) {
      return res.status(401).json({ error: "Admin auth required" });
    }

    const payload = jwt.verify(token, ADMIN_JWT_SECRET);
    if (!payload?.isAdmin) {
      return res.status(403).json({ error: "Forbidden" });
    }

    req.admin = { isAdmin: true };
    return next();
  } catch (e) {
    return res.status(401).json({ error: "Invalid or expired admin session" });
  }
};
