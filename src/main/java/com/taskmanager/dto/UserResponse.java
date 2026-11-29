package com.taskmanager.dto;

import com.taskmanager.entity.User;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Public account representation; excludes password and password hash.")
public record UserResponse(Long id, String username, String email) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getEmail());
    }
}
