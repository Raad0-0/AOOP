package com.example.flashcard.service;

import com.example.flashcard.model.User;
import java.util.List;

public interface UserService {
    List<User> listAllUsers() throws Exception;
    User updateUserRole(String userId, String role) throws Exception;
    void deleteUser(String userId) throws Exception;
}
