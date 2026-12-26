package com.immogest.web.security;

/**
 * Safe user projection exposed to JSP views; never holds tokens or JPA entities.
 */
public record CurrentUserView(
        boolean authenticated,
        String subject,
        String role,
        String displayName,
        String email
) {
    public static CurrentUserView anonymous() {
        return new CurrentUserView(false, null, null, null, null);
    }

    public boolean hasRole(String targetRole) {
        return authenticated && targetRole != null && targetRole.equals(role);
    }
}
