package com.immogest.core.ejb;

import com.immogest.core.dto.OwnerMandateCreateRequest;
import com.immogest.core.dto.OwnerMandateCreatedDto;
import com.immogest.core.entity.MandatGestion;
import com.immogest.core.entity.Proprietaire;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Objects;

/** F-02 creation flow; existing-owner edits require a separate portfolio authorization contract. */
@Stateless
@RolesAllowed("GESTIONNAIRE")
@TransactionAttribute(TransactionAttributeType.REQUIRED)
public class OwnerMandateService {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    public OwnerMandateService() {
    }

    OwnerMandateService(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public OwnerMandateCreatedDto createOwnerWithMandate(OwnerMandateCreateRequest request) {
        Objects.requireNonNull(request, "request");
        validate(request);

        Proprietaire owner = new Proprietaire();
        owner.setNom(request.nom().trim());
        owner.setPrenom(request.prenom().trim());
        owner.setEmail(request.email().trim().toLowerCase(Locale.ROOT));
        owner.setTelephone(trimOrNull(request.telephone()));
        owner.setIban(trimOrNull(request.iban()));
        owner.setAdresse(trimOrNull(request.adresse()));
        entityManager.persist(owner);

        MandatGestion mandate = new MandatGestion();
        mandate.setProprietaire(owner);
        mandate.setReference(request.mandatReference().trim());
        mandate.setTauxHonoraires(request.tauxHonoraires());
        mandate.setDateDebut(request.dateDebut());
        mandate.setDateFin(request.dateFin());
        entityManager.persist(mandate);
        entityManager.flush();

        return new OwnerMandateCreatedDto(owner.getId(), mandate.getId());
    }

    private void validate(OwnerMandateCreateRequest request) {
        required(request.nom(), 100, "Owner last name");
        required(request.prenom(), 100, "Owner first name");
        required(request.email(), 150, "Owner email");
        required(request.mandatReference(), 50, "Mandate reference");
        optional(request.telephone(), 30, "Phone");
        optional(request.iban(), 64, "IBAN");
        optional(request.adresse(), 255, "Address");
        if (!request.email().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new IllegalArgumentException("Invalid owner email");
        }
        BigDecimal rate = request.tauxHonoraires();
        if (rate == null || rate.signum() < 0 || rate.compareTo(new BigDecimal("100")) > 0
                || rate.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Invalid management fee percentage");
        }
        if (request.dateDebut() == null || request.dateFin() == null
                || request.dateFin().isBefore(request.dateDebut())) {
            throw new IllegalArgumentException("Invalid mandate dates");
        }
    }

    private void required(String value, int maxLength, String label) {
        if (value == null || value.isBlank() || value.trim().length() > maxLength) {
            throw new IllegalArgumentException(label + " is required and must fit the database column");
        }
    }

    private void optional(String value, int maxLength, String label) {
        if (value != null && value.trim().length() > maxLength) {
            throw new IllegalArgumentException(label + " exceeds the database column length");
        }
    }

    private String trimOrNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
