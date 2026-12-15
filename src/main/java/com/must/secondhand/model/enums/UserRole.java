package com.must.secondhand.model.enums;

/**
 * Campus account role chosen at registration. Each role owns a campus e-mail domain:
 * students use {@code @student.must.edu.mo}, teachers use {@code @must.edu.mo}.
 */
public enum UserRole {
    STUDENT("Student", "@student.must.edu.mo"),
    TEACHER("Teacher", "@must.edu.mo");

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
