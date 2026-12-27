package com.immogest.web.security;

import jakarta.ejb.Stateless;
import jakarta.persistence.*;
import java.util.List;

/** Creates the local profile once; inactive or already-linked accounts are never reclaimed. */
@Stateless
public class LocalUserProfileService {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager em;
    private final ClerkProfileClient profiles;
    public LocalUserProfileService() { profiles = new ClerkProfileClient(); }
    LocalUserProfileService(EntityManager em, ClerkProfileClient profiles) { this.em = em; this.profiles = profiles; }

    public CurrentUserView ensureProfile(CurrentUserView user) {
        if (user == null || !user.authenticated() || !Role.ALL.contains(user.role()))
            throw new SecurityException("Authenticated identity required");
        List<Object[]> existing = findBySubject(user.subject());
        if (!existing.isEmpty()) return view(user, existing.get(0));
        ClerkProfileClient.Profile profile = profiles.fetch(user.subject());
        // Serialize first requests for this subject and verified email, including different browser tabs.
        em.createNativeQuery("SELECT pg_advisory_xact_lock(hashtext(:identity))")
                .setParameter("identity", profile.email().toLowerCase(java.util.Locale.ROOT)).getSingleResult();
        existing = findBySubject(user.subject());
        if (!existing.isEmpty()) return view(user, existing.get(0));
        @SuppressWarnings("unchecked")
        List<Object[]> matches = em.createNativeQuery("SELECT clerk_id, actif FROM utilisateur WHERE LOWER(email) = LOWER(:email) FOR UPDATE")
                .setParameter("email", profile.email()).getResultList();
        if (!matches.isEmpty()) {
            Object[] account = matches.get(0);
            if (!Boolean.TRUE.equals(account[1]) || (account[0] != null && !account[0].toString().isBlank()))
                throw new SecurityException("Account cannot be linked automatically");
            em.createNativeQuery("UPDATE utilisateur SET clerk_id = :sub WHERE LOWER(email) = LOWER(:email) AND (clerk_id IS NULL OR BTRIM(clerk_id) = '')")
                    .setParameter("sub", user.subject()).setParameter("email", profile.email()).executeUpdate();
        } else {
            em.createNativeQuery("""
                    INSERT INTO utilisateur (clerk_id, login, email, nom, prenom, role, actif)
                    VALUES (:sub, :sub, :email, :nom, :prenom, :role, true)
                    """).setParameter("sub", user.subject()).setParameter("email", profile.email())
                    .setParameter("nom", fit(profile.lastName())).setParameter("prenom", fit(profile.firstName()))
                    .setParameter("role", user.role()).executeUpdate();
            em.createNativeQuery("""
                    INSERT INTO journal_audit (utilisateur_login, action, entite, details, adresse_ip)
                    VALUES (:sub, 'CREATION', 'UTILISATEUR', 'Profil local initialise depuis une identite Clerk verifiee', '0.0.0.0')
                    """).setParameter("sub", user.subject()).executeUpdate();
        }
        return view(user, findBySubject(user.subject()).get(0));
    }

    /**
     * 0.77: true only when a local row exists for this Clerk subject and is
     * deactivated. Unknown subjects are not deactivated here: first-login
     * profile creation (ensureProfile) and role checks govern them.
     */
    public boolean isDeactivated(String subject) {
        if (subject == null || subject.isBlank()) return false;
        @SuppressWarnings("unchecked")
        List<Object> rows = em.createNativeQuery(
                        "SELECT actif FROM utilisateur WHERE clerk_id = :sub OR login = :sub")
                .setParameter("sub", subject).setMaxResults(1).getResultList();
        return !rows.isEmpty() && !Boolean.TRUE.equals(rows.get(0));
    }

    @SuppressWarnings("unchecked")
    private List<Object[]> findBySubject(String subject) {
        return em.createNativeQuery("SELECT actif, prenom, nom, email FROM utilisateur WHERE clerk_id = :sub")
                .setParameter("sub", subject).setMaxResults(1).getResultList();
    }
    private static String fit(String value) { return value == null ? "" : value.substring(0, Math.min(100, value.length())); }
    private static CurrentUserView view(CurrentUserView user, Object[] row) {
        if (!Boolean.TRUE.equals(row[0])) throw new SecurityException("Account inactive");
        String name = ((row[1] == null ? "" : row[1]) + " " + (row[2] == null ? "" : row[2])).trim();
        String email = row[3] == null ? null : row[3].toString();
        return new CurrentUserView(true, user.subject(), user.role(), name.isBlank() ? email : name, email);
    }
}
