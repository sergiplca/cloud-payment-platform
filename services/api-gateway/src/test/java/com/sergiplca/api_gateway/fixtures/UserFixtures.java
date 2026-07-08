package com.sergiplca.api_gateway.fixtures;

import com.sergiplca.api_gateway.model.entity.User;

import java.time.LocalDateTime;
import java.util.List;

public class UserFixtures {

    public static User getUser(Long id, String username, String passwordHash) {

        var user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setPasswordHash(passwordHash);
        user.setRoles(List.of("USER"));
        user.setEnabled(true);
        user.setCreationTimestamp(LocalDateTime.now());

        return user;
    }
}
