package com.must.secondhand.dto;

import com.must.secondhand.model.entity.User;
import com.must.secondhand.model.enums.UserRole;

import java.time.Instant;

/** Admin-facing user row: enough to moderate, without exposing credentials. */
public record AdminUserView(
        Long id,
        String name,
        String studentNo,
        String email,
        UserRole role,
        String roleLabel,
        boolean admin,
        boolean banned,
        String bannedReason,
        Instant bannedAt,
        Instant bannedUntil,
        Instant createdAt
) {

    public static AdminUserView of(User user, boolean admin) {
        UserRole role = user.getRole();
        String visibleNo = user.getStudentNo() != null && user.getStudentNo().startsWith("T:")
                ? "" : user.getStudentNo();
        return new AdminUserView(user.getId(), user.getName(), visibleNo, user.getEmail(),
                role, role.getLabel(), admin, user.isBanned(), user.getBannedReason(),
                user.getBannedAt(), user.getBannedUntil(), user.getCreatedAt());
    }
}
