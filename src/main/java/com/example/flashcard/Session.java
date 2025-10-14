package com.example.flashcard;

import org.json.JSONObject;

import java.util.Base64;
import java.util.UUID;

public final class Session {

    private static final Session INSTANCE = new Session();

    private String token;
    // Numeric id for legacy APIs (e.g., users.user_id INT)
    private int userId;
    // String id for systems using VARCHAR/UUID; may be null
    private String userIdStr;
    private JSONObject user; // optional full user payload

    // New: cached role for routing (e.g., "guardian", "student", "general")
    private String role;

    private Session() {}

    public static Session getInstance() {
        return INSTANCE;
    }

    // Token
    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }

    // Numeric User id (legacy)
    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    // String/UUID user id (optional)
    public String getUserIdStr() { return userIdStr; }
    public void setUserIdStr(String userIdStr) { this.userIdStr = safe(userIdStr); }

    // Role accessors
    public String getRole() { return role; }
    public void setRole(String role) { this.role = safe(role); }

    // Parsed UUID if userIdStr is a valid UUID; else null
    public UUID getUserUuid() {
        try {
            return userIdStr != null ? UUID.fromString(userIdStr) : null;
        } catch (Exception e) {
            return null;
        }
    }

    // Full user JSON (optional)
    public JSONObject getUser() { return user; }
    public void setUser(JSONObject user) {
        this.user = user;
        if (user != null) {
            // Prefer explicit string UUID keys
            if (user.has("user_uuid")) setUserIdStr(user.optString("user_uuid", null));
            else if (user.has("uuid")) setUserIdStr(user.optString("uuid", null));
            else if (user.has("user_id_str")) setUserIdStr(user.optString("user_id_str", null));
            else if (user.has("id_str")) setUserIdStr(user.optString("id_str", null));
            else if (user.has("id")) {
                Object idVal = user.opt("id");
                if (idVal instanceof String s) setUserIdStr(s);
            }

            // Also try numeric keys
            int id = user.has("user_id") ? user.optInt("user_id", 0) : user.optInt("id", 0);
            if (id > 0) this.userId = id;

            // If string id still empty and a numeric id exists, expose it as string too
            if (this.userIdStr == null && this.userId > 0) {
                this.userIdStr = String.valueOf(this.userId);
            }

            // New: attempt to populate role from common fields
            applyRoleFromUser(user);
        }
    }

    // Convenience
    public boolean isAuthenticated() { return token != null && !token.isBlank(); }
    public boolean isLoggedIn() { return isAuthenticated() && (userId > 0 || (userIdStr != null && !userIdStr.isBlank())); }

    public void clear() {
        token = null;
        userId = 0;
        userIdStr = null;
        user = null;
        role = null;
    }

    // Helpers

    // Populate role from common user JSON shapes, if present
    public void applyRoleFromUser(JSONObject u) {
        if (u == null) return;
        String r = null;
        if (u.has("role")) r = u.optString("role", null);
        else if (u.has("user_role")) r = u.optString("user_role", null);
        else if (u.has("type")) r = u.optString("type", null);
        else if (u.has("account_type")) r = u.optString("account_type", null);
        setRole(r);
    }

    // Populate role by decoding JWT payload (no signature verify) as a fallback
    public void applyRoleFromTokenIfMissing() {
        if (this.role != null && !this.role.isBlank()) return;
        if (this.token == null || this.token.isBlank()) return;
        try {
            String[] parts = this.token.split("\\.");
            if (parts.length < 2) return;
            String payloadJson = new String(Base64.getUrlDecoder().decode(parts[1]));
            JSONObject payload = new JSONObject(payloadJson);
            String r = payload.optString("role", null);
            setRole(r);
        } catch (Exception ignore) {
            // leave role unset if decoding fails
        }
    }

    // Case-insensitive role check
    public boolean isRole(String... options) {
        if (role == null) return false;
        for (String s : options) if (role.equalsIgnoreCase(s)) return true;
        return false;
    }

    private static String safe(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
