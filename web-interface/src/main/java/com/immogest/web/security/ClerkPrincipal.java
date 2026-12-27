package com.immogest.web.security;

import jakarta.security.enterprise.CallerPrincipal;

import java.util.Objects;

/**
 * Container principal for an authenticated Clerk user (mini-step 0.67).
 *
 * <p>The principal name is the Clerk {@code sub} claim. The validated role is
 * also passed to the container as the single security group, so
 * {@code @RolesAllowed} and {@code isUserInRole} keep working; this type only
 * adds the identity details later features need (F-33 administration, F-35
 * delegation, RM-08 audit) without re-parsing the JWT. It never holds the
 * token itself.</p>
 */
public final class ClerkPrincipal extends CallerPrincipal {

    private final String role;
    private final String email;
    private final String displayName;

    public ClerkPrincipal(String subject, String role, String email, String displayName) {
        super(Objects.requireNonNull(subject, "subject"));
        this.role = role;
        this.email = email;
        this.displayName = displayName;
    }

    /** Clerk user id ({@code sub} claim), same as {@link #getName()}. */
    public String subject() {
        return getName();
    }

    /** Validated project role, one of the seven values in {@link Role}. */
    public String role() {
        return role;
    }

    public String email() {
        return email;
    }

    public String displayName() {
        return displayName;
    }
}
