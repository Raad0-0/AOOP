package com.example.flashcard.service.http;

import com.example.flashcard.model.User;
import com.example.flashcard.service.UserService;
import com.example.flashcard.Session;
import com.example.flashcard.ApiClient;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.json.JSONObject;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

public class HttpUserService implements UserService {

    private final HttpClient http;
    private final ObjectMapper om;
    private final String baseUrl;

    public HttpUserService(HttpClient http, ObjectMapper om, String baseUrl) {
        this.http = http;
        this.om = om;
        this.baseUrl = baseUrl;
    }

    @Override
    public List<User> listAllUsers() throws Exception {
        var req = ApiClient.authJson("/admin/users").GET().build();
        var resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() / 100 != 2) {
            throw new RuntimeException("Failed to fetch users: HTTP " + resp.statusCode());
        }
        return om.readValue(resp.body(), new TypeReference<List<User>>() {});
    }

    @Override
    public User updateUserRole(String userId, String role) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("role", role);

        var req = ApiClient.patchJsonAuth("/admin/users/" + userId + "/role", payload);
        var resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() / 100 != 2) {
            throw new RuntimeException("Failed to update role: HTTP " + resp.statusCode());
        }
        return om.readValue(resp.body(), User.class);
    }

    @Override
    public void deleteUser(String userId) throws Exception {
        var req = ApiClient.deleteAuth("/admin/users/" + userId);
        var resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() / 100 != 2) {
            throw new RuntimeException("Failed to delete user: HTTP " + resp.statusCode());
        }
    }
}
