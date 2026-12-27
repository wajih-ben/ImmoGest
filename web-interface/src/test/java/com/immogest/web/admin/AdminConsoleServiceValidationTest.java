package com.immogest.web.admin;

import com.immogest.web.admin.AdminConsoleService.UserCreateRequest;
import com.immogest.web.security.Role;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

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
}
