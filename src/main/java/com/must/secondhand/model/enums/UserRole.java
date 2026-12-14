package com.must.secondhand.model.enums;

/**
 * Campus account role chosen at registration. Each role owns a campus e-mail domain:
 * students use {@code @student.must.edu.mo}, teachers use {@code @teacher.must.edu.mo}.
 * The student number field stays the single identifier for both roles.
 */
public enum UserRole {
    STUDENT("Student", "@student.must.edu.mo"),
    TEACHER("Teacher", "@teacher.must.edu.mo");

    private final String label;
    private final String domain;

    UserRole(String label, String domain) {
        this.label = label;
        this.domain = domain;
    }

    public String getLabel() {
        return label;
    }

    public String getDomain() {
        return domain;
    }
}
