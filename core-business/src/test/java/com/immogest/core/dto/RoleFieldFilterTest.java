package com.immogest.core.dto;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** S-08 : meme ressource, champs sensibles selon le role. */
class RoleFieldFilterTest {

    private final ApplicationDto application = new ApplicationDto(
            77L, 10L, 88L, new BigDecimal("9000.00"), true, "SOUMISE");

    private final OwnerMandateDetailsDto mandate = new OwnerMandateDetailsDto(
            5L, 6L, "Alami", "Nadia", "nadia@example.com", "0600000000",
            "MA64011519000001205000534921", "1 rue Test", "MANDAT-1",
            new BigDecimal("8.00"), LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1), "ACTIF");

    private final BienDetailsDto bien = new BienDetailsDto(
            10L, "BIEN-10", "APPARTEMENT", 5L, 6L, 2L, 3L,
            "12 rue Secrete", "Fes", "Centre", "30000",
            new BigDecimal("80"), 3, new BigDecimal("4500"), new BigDecimal("300"),
            "DISPONIBLE", 4, 2, true, false, null, null, null, null);

    @Test
    void proprietaireNeverSeesCandidateIncome() {
        assertNull(RoleFieldFilter.applicationForRole(application, "PROPRIETAIRE").revenusFoyer());
        assertEquals("SOUMISE", RoleFieldFilter.applicationForRole(application, "PROPRIETAIRE").statut());
    }

    @Test
    void managerAndCandidateSeeIncome() {
        assertEquals(new BigDecimal("9000.00"),
                RoleFieldFilter.applicationForRole(application, "GESTIONNAIRE").revenusFoyer());
        assertEquals(new BigDecimal("9000.00"),
                RoleFieldFilter.applicationForRole(application, "LOCATAIRE").revenusFoyer());
    }

    @Test
    void unknownOrMissingRoleIsMostRestrictive() {
        assertNull(RoleFieldFilter.applicationForRole(application, null).revenusFoyer());
        assertNull(RoleFieldFilter.applicationForRole(application, "SUPERUSER").revenusFoyer());
        assertNull(RoleFieldFilter.ownerMandateForRole(mandate, null).iban());
        assertNull(RoleFieldFilter.bienDetailsForRole(bien, "").rue());
    }

    @Test
    void ibanOnlyForManagerAdminAndComptable() {
        assertEquals(mandate.iban(), RoleFieldFilter.ownerMandateForRole(mandate, "GESTIONNAIRE").iban());
        assertEquals(mandate.iban(), RoleFieldFilter.ownerMandateForRole(mandate, "COMPTABLE").iban());
        assertNull(RoleFieldFilter.ownerMandateForRole(mandate, "COMPTABLE").telephone());
        assertNull(RoleFieldFilter.ownerMandateForRole(mandate, "PROPRIETAIRE").iban());
        assertNull(RoleFieldFilter.ownerMandateForRole(mandate, "LOCATAIRE").email());
    }

    @Test
    void internalPropertyFieldsHiddenOutsideManagement() {
        BienDetailsDto publicView = RoleFieldFilter.bienDetailsForRole(bien, "LOCATAIRE");
        assertNull(publicView.proprietaireId());
        assertNull(publicView.mandatId());
        assertNull(publicView.rue());
        assertNull(publicView.version());
        assertEquals("Fes", publicView.ville());
        assertEquals(6L, RoleFieldFilter.bienDetailsForRole(bien, "GESTIONNAIRE").mandatId());
    }
}
