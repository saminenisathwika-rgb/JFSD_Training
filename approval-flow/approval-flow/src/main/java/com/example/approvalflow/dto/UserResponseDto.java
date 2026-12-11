package com.example.approvalflow.dto;

import com.example.approvalflow.enums.Role;
import com.example.approvalflow.model.User;

/** Safe view of a user - passwordHash is intentionally missing. */
public record UserResponseDto(
        String id, String name, String email, Role role,
        boolean active, int activeRequestCount
) {
    public static UserResponseDto from(User u) {
        return new UserResponseDto(u.getId(), u.getName(), u.getEmail(), u.getRole(),
                u.isActive(), u.getActiveRequestCount());
    }
}
