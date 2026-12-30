package com.immogest.web.admin;

import com.immogest.core.audit.AuditTrailService;
import com.immogest.web.admin.AdminConsoleService.UserCreateRequest;
import com.immogest.web.security.Role;
import jakarta.annotation.security.RolesAllowed;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 0.74: service-layer validation must hold even if a caller bypasses the
 * servlet form checks. All cases fail before any EntityManager use.
 */
class AdminConsoleServiceValidationTest {

    private final AdminConsoleService service = new AdminConsoleService();

    @Test
    void createUserRejectsBlankIdentityAndBadEmail() {
        assertThrows(IllegalArgumentException.class, () -> service.createUser(
                "user_admin", Role.ADMIN,
                new UserCreateRequest(null, " ", "a@b.ma", "Nom", "Prenom", null, Role.LOCATAIRE, null),
                "127.0.0.1"));
        assertThrows(IllegalArgumentException.class, () -> service.createUser(
                "user_admin", Role.ADMIN,
                new UserCreateRequest(null, "login1", "not-an-email", "Nom", "Prenom", null, Role.LOCATAIRE, null),
                "127.0.0.1"));
        assertThrows(IllegalArgumentException.class, () -> service.createUser(
                "user_admin", Role.ADMIN,
                new UserCreateRequest(null, "login1", "a@b.ma", "Nom", "Prenom", null, "SUPERUSER", null),
                "127.0.0.1"));
    }

    @Test
    void agencyAndTypeValidationAndAdminOnly() {
        assertThrows(IllegalArgumentException.class, () -> service.createAgency(
                "user_admin", Role.ADMIN, "", "Fes", "Rue 1", null, null, "127.0.0.1"));
        assertThrows(IllegalArgumentException.class, () -> service.createAgency(
                "user_admin", Role.ADMIN, "Agence", "Fes", "Rue 1", null, "bad", "127.0.0.1"));
        assertThrows(IllegalArgumentException.class, () -> service.createPropertyType(
                "user_admin", Role.ADMIN, "VILLA", " ", "127.0.0.1"));
        assertThrows(SecurityException.class, () -> service.updateAgency(
                "user_mgr", Role.GESTIONNAIRE, 1L, "Agence", "Fes", "Rue 1", null, null, "127.0.0.1"));
        assertThrows(IllegalArgumentException.class, () -> service.updateAgency(
                "user_admin", Role.ADMIN, 0L, "Agence", "Fes", "Rue 1", null, null, "127.0.0.1"));
        assertThrows(SecurityException.class, () -> service.updatePropertyTypeLabel(
                "user_loc", Role.LOCATAIRE, 1L, "Villa", "127.0.0.1"));
        assertThrows(IllegalArgumentException.class, () -> service.updatePropertyTypeLabel(
                "user_admin", Role.ADMIN, 1L, "", "127.0.0.1"));
    }

    @Test
    void serviceIsAdminOnlyByAnnotation() {
        RolesAllowed allowed = AdminConsoleService.class.getAnnotation(RolesAllowed.class);
        assertNotNull(allowed);
        assertArrayEquals(new String[]{Role.ADMIN}, allowed.value());
    }

    @Test
    void clerkRejectionIsAnApplicationErrorWithItsValidationCode() {
        ClerkAdminClient clerk = mock(ClerkAdminClient.class);
        when(clerk.createUser(anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(new ClerkAdminClient.CreatedUser(null, "form_password_length_too_short:password"));
        AdminConsoleService svc = new AdminConsoleService(mock(EntityManager.class), clerk);

        ClerkProvisioningException error = assertThrows(ClerkProvisioningException.class,
                () -> svc.provisionUser("user_admin", Role.ADMIN,
                        new UserCreateRequest(null, "login1", "a@b.ma", "Nom", "Prenom", null,
                                Role.LOCATAIRE, null), "locally-valid-password", "127.0.0.1"));

        assertEquals("form_password_length_too_short:password", error.statusCode());
    }

    @Test
    void adminActionAuditDelegatesToCoreAuditTrail() {
        EntityManager em = mock(EntityManager.class);
        Query query = mock(Query.class);
        when(em.createNativeQuery(anyString())).thenReturn(query);
        when(query.setParameter(anyString(), org.mockito.ArgumentMatchers.any())).thenReturn(query);
        when(query.getSingleResult()).thenReturn(7L);
        AuditTrailService audit = mock(AuditTrailService.class);
        AdminConsoleService svc = new AdminConsoleService(em, mock(ClerkAdminClient.class), audit);

        long id = svc.createAgency("user_admin", Role.ADMIN, "Agence Fes", "Fes",
                "Rue 1", null, null, "127.0.0.1");

        assertEquals(7L, id);
        verify(audit).record(eq("user_admin"), eq("CREATION"), eq("AGENCE"), eq(7L),
                eq("Agence Fes (Fes)"), eq("127.0.0.1"));
    }
}
