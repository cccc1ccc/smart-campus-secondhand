package com.must.secondhand.dto;

import com.must.secondhand.model.entity.User;
import com.must.secondhand.model.enums.UserRole;

import java.time.Instant;

/** Owner-only view of the account (SEC-1.2). */
public record UserView(
        Long id,
        String name,
        String studentNo,
        String email,
        String contact,
        UserRole role,
        String roleLabel,
        boolean admin,
        Instant createdAt
) {

    public static UserView of(User user, boolean admin) {
        UserRole role = user.getRole();
        String visibleNo = user.getStudentNo() != null && user.getStudentNo().startsWith("T:")
                ? "" : user.getStudentNo();
        return new UserView(user.getId(), user.getName(), visibleNo, user.getEmail(),
                user.getContact(), role, role.getLabel(), admin, user.getCreatedAt());
    }
}
