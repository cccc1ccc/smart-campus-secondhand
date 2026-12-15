package com.must.secondhand.service;

import com.must.secondhand.common.BizException;
import com.must.secondhand.model.entity.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Decides who is an administrator. The list lives in {@code app.admin.student-numbers}
 * (comma separated), so granting or revoking admin rights never needs a database edit and
 * takes effect on the very next request. Administrator status is not stored as a user role.
 */
@Component
public class AdminAccess {

    private final Set<String> adminIdentifiers;

    public AdminAccess(@Value("${app.admin.student-numbers:}") String configured) {
        this.adminIdentifiers = Arrays.stream(configured.split(","))
                .map(value -> value.trim().toLowerCase(Locale.ROOT))
                .filter(value -> !value.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    public boolean isConfiguredAdmin(String identifier) {
        return identifier != null && adminIdentifiers.contains(identifier.trim().toLowerCase(Locale.ROOT));
    }

    public boolean isAdmin(User user) {
        return user != null && (isConfiguredAdmin(user.getStudentNo()) || isConfiguredAdmin(user.getEmail()));
    }

    /** Throws 403 unless the account's number is on the configured admin list. */
    public void requireAdmin(User user) {
        if (!isAdmin(user)) {
            throw BizException.forbidden("Administrator access is required");
        }
    }
}
