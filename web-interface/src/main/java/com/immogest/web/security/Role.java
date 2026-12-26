package com.immogest.web.security;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Exact seven RBAC roles defined by the ImmoGest architecture.
 * Aligned with S-02: missing or unknown Clerk roles are rejected.
 */
public final class Role {

    public static final String ADMIN = "ADMIN";
    public static final String GESTIONNAIRE = "GESTIONNAIRE";
    public static final String AGENT_VISITE = "AGENT_VISITE";
    public static final String TECHNICIEN = "TECHNICIEN";
    public static final String PROPRIETAIRE = "PROPRIETAIRE";
    public static final String COMPTABLE = "COMPTABLE";
    public static final String LOCATAIRE = "LOCATAIRE";

    public static final Set<String> ALL = Set.of(
            ADMIN, GESTIONNAIRE, AGENT_VISITE, TECHNICIEN, PROPRIETAIRE, COMPTABLE, LOCATAIRE
    );

    private Role() {
    }

    public static Optional<String> normalize(String rawRole) {
        if (rawRole == null || rawRole.isBlank()) {
            return Optional.empty();
        }
        String candidate = rawRole.trim().toUpperCase(Locale.ROOT);
        if (ALL.contains(candidate)) {
            return Optional.of(candidate);
        }
        return Optional.empty();
    }
}
