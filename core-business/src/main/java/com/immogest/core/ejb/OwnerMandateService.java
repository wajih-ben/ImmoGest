package com.immogest.core.ejb;

import com.immogest.core.dto.OwnerMandateCreateRequest;
import com.immogest.core.dto.OwnerMandateCreatedDto;
import com.immogest.core.dto.OwnerMandateDetailsDto;
import com.immogest.core.dto.RoleFieldFilter;
import com.immogest.core.dto.MandateTermsRequest;
import com.immogest.core.dto.OwnerPageDto;
import com.immogest.core.dto.OwnerSummaryDto;
import com.immogest.core.dto.OwnerPortfolioCreateRequest;
import com.immogest.core.dto.OwnerPortfolioCreatedDto;
import com.immogest.core.entity.MandatGestion;
import com.immogest.core.entity.Proprietaire;
import com.immogest.core.entity.Utilisateur;
import jakarta.annotation.security.RolesAllowed;
import jakarta.annotation.Resource;
import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.TransactionSynchronizationRegistry;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;
import java.util.List;
import java.util.Objects;

/** F-02 creation and conservative direct-portfolio owner maintenance. */
@Stateless
@RolesAllowed("GESTIONNAIRE")
@TransactionAttribute(TransactionAttributeType.REQUIRED)
public class OwnerMandateService {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @EJB
    private ManagerAccess managerAccess;

    @EJB
    private BienManagementService properties;

    @Resource
    private TransactionSynchronizationRegistry transactions;

    public OwnerMandateService() {
    }

    OwnerMandateService(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    OwnerMandateService(EntityManager entityManager, ManagerAccess managerAccess) {
        this.entityManager = entityManager;
        this.managerAccess = managerAccess;
    }

    /** Internal half of the atomic first-property workflow. */
    OwnerMandateCreatedDto createOwnerWithMandate(OwnerMandateCreateRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Owner and mandate details are required");
        }
        validate(request);

        List<Utilisateur> accounts = entityManager.createQuery("""
                        SELECT u FROM Utilisateur u WHERE LOWER(u.email) = LOWER(:email)
                        """, Utilisateur.class)
                .setParameter("email", request.email().trim())
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .setMaxResults(1)
                .getResultList();
        Utilisateur account = accounts.isEmpty() ? null : accounts.get(0);
        if (account != null && (!"PROPRIETAIRE".equals(account.getRole())
                || !Boolean.TRUE.equals(account.getActif()))) {
            throw new IllegalStateException("The existing account must be an active owner account");
        }

        Proprietaire owner = new Proprietaire();
        if (account != null) owner.setUtilisateur(account);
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

    public OwnerPortfolioCreatedDto createOwnerWithFirstProperty(OwnerPortfolioCreateRequest request) {
        if (request == null || request.owner() == null || request.firstProperty() == null
                || request.firstProperty().proprietaireId() != null
                || request.firstProperty().mandatId() != null) {
            throw new IllegalArgumentException("Owner and first property details are required");
        }
        long managerId = managerAccess.current().getId();
        OwnerMandateCreatedDto created = createOwnerWithMandate(request.owner());
        OwnerCreationClaim.record(transactions, created.proprietaireId(), managerId);
        Long bienId = properties.create(request.firstProperty().withOwnerAndMandate(
                created.proprietaireId(), created.mandatId()));
        return new OwnerPortfolioCreatedDto(created.proprietaireId(), created.mandatId(), bienId);
    }

    /** Claims an active owner account and creates its profile, mandate and first property atomically. */
    public OwnerPortfolioCreatedDto createFirstPropertyForAccount(long accountId,
                                                                  MandateTermsRequest terms,
                                                                  com.immogest.core.dto.BienCreateRequest property) {
        if (accountId <= 0 || terms == null || property == null
                || property.proprietaireId() != null || property.mandatId() != null) {
            throw new IllegalArgumentException("Owner account and first-property details are required");
        }
        Utilisateur manager = managerAccess.current();
        Utilisateur account = entityManager.find(Utilisateur.class, accountId, LockModeType.PESSIMISTIC_WRITE);
        if (account == null || !"PROPRIETAIRE".equals(account.getRole())
                || !Boolean.TRUE.equals(account.getActif())) {
            throw new IllegalArgumentException("Active owner account not found");
        }
        Long managerAgencyId = manager.getAgence() == null ? null : manager.getAgence().getId();
        Long ownerAgencyId = account.getAgence() == null ? null : account.getAgence().getId();
        if (!Objects.equals(managerAgencyId, ownerAgencyId)) {
            throw new SecurityException("Owner account is outside the manager agency");
        }
        Long existing = entityManager.createQuery("""
                        SELECT COUNT(p) FROM Proprietaire p
                        WHERE p.utilisateur.id = :accountId OR LOWER(p.email) = LOWER(:email)
                        """, Long.class)
                .setParameter("accountId", accountId)
                .setParameter("email", account.getEmail())
                .getSingleResult();
        if (existing != null && existing > 0) {
            throw new IllegalStateException("Owner profile already exists");
        }
        return createOwnerWithFirstProperty(new OwnerPortfolioCreateRequest(
                new OwnerMandateCreateRequest(account.getNom(), account.getPrenom(), account.getEmail(),
                        account.getTelephone(), null, null, terms.reference(), terms.tauxHonoraires(),
                        terms.dateDebut(), terms.dateFin()), property));
    }

    public OwnerPageDto listOwners(int page, int pageSize) {
        if (page < 0 || pageSize < 1 || pageSize > 100 || page > Integer.MAX_VALUE / pageSize) {
            throw new IllegalArgumentException("Invalid owner page or size");
        }
        List<Long> managerIds = managerAccess.accessibleManagerIds();
        String scope = """
                FROM Proprietaire p
                WHERE EXISTS (SELECT b.id FROM Bien b
                              WHERE b.proprietaire = p AND b.gestionnaire.id IN :managerIds)
                  AND NOT EXISTS (SELECT other.id FROM Bien other
                                  WHERE other.proprietaire = p
                                    AND other.gestionnaire.id NOT IN :managerIds)
                """;
        List<OwnerSummaryDto> items = entityManager.createQuery(
                        "SELECT p " + scope + " ORDER BY p.nom, p.prenom, p.id", Proprietaire.class)
                .setParameter("managerIds", managerIds)
                .setFirstResult(page * pageSize)
                .setMaxResults(pageSize)
                .getResultList().stream()
                .map(owner -> new OwnerSummaryDto(owner.getId(), owner.getNom(),
                        owner.getPrenom(), owner.getEmail()))
                .toList();
        long total = entityManager.createQuery("SELECT COUNT(p) " + scope, Long.class)
                .setParameter("managerIds", managerIds)
                .getSingleResult();
        return new OwnerPageDto(items, total, page, pageSize);
    }

    public OwnerMandateDetailsDto get(long ownerId, long mandateId) {
        validateIds(ownerId, mandateId);
        Proprietaire owner = entityManager.find(Proprietaire.class, ownerId);
        MandatGestion mandate = entityManager.find(MandatGestion.class, mandateId);
        requirePair(owner, mandate);
        requireExclusivePortfolio(ownerId);
        return details(owner, mandate);
    }

    public List<OwnerMandateDetailsDto> list(long ownerId) {
        validateOwnerId(ownerId);
        Proprietaire owner = entityManager.find(Proprietaire.class, ownerId);
        if (owner == null) {
            throw new EntityNotFoundException("Owner not found");
        }
        requireExclusivePortfolio(ownerId);
        return entityManager.createQuery("""
                        SELECT m FROM MandatGestion m WHERE m.proprietaire.id = :ownerId
                        ORDER BY m.dateDebut DESC, m.id DESC
                        """, MandatGestion.class)
                .setParameter("ownerId", ownerId)
                .getResultList().stream().map(mandate -> details(owner, mandate)).toList();
    }

    public OwnerMandateDetailsDto createMandate(long ownerId, MandateTermsRequest request) {
        validateOwnerId(ownerId);
        if (request == null) {
            throw new IllegalArgumentException("Mandate terms are required");
        }
        validateMandate(request.reference(), request.tauxHonoraires(),
                request.dateDebut(), request.dateFin());
        Proprietaire owner = entityManager.find(Proprietaire.class, ownerId,
                LockModeType.PESSIMISTIC_WRITE);
        if (owner == null) {
            throw new EntityNotFoundException("Owner not found");
        }
        requireExclusivePortfolio(ownerId);
        MandatGestion mandate = new MandatGestion();
        mandate.setProprietaire(owner);
        mandate.setReference(request.reference().trim());
        mandate.setTauxHonoraires(request.tauxHonoraires());
        mandate.setDateDebut(request.dateDebut());
        mandate.setDateFin(request.dateFin());
        entityManager.persist(mandate);
        entityManager.flush();
        return details(owner, mandate);
    }

    public OwnerMandateDetailsDto update(long ownerId, long mandateId,
                                         OwnerMandateCreateRequest request) {
        validateIds(ownerId, mandateId);
        if (request == null) {
            throw new IllegalArgumentException("Owner and mandate details are required");
        }
        validate(request);
        // F-01 takes a read lock on these rows before linking a new property.
        Proprietaire owner = entityManager.find(Proprietaire.class, ownerId,
                LockModeType.PESSIMISTIC_WRITE);
        MandatGestion mandate = entityManager.find(MandatGestion.class, mandateId,
                LockModeType.PESSIMISTIC_WRITE);
        requirePair(owner, mandate);
        requireExclusivePortfolio(ownerId);
        owner.setNom(request.nom().trim());
        owner.setPrenom(request.prenom().trim());
        owner.setEmail(request.email().trim().toLowerCase(Locale.ROOT));
        owner.setTelephone(trimOrNull(request.telephone()));
        owner.setIban(trimOrNull(request.iban()));
        owner.setAdresse(trimOrNull(request.adresse()));
        mandate.setReference(request.mandatReference().trim());
        mandate.setTauxHonoraires(request.tauxHonoraires());
        mandate.setDateDebut(request.dateDebut());
        mandate.setDateFin(request.dateFin());
        entityManager.flush();
        return details(owner, mandate);
    }

    private void validateIds(long ownerId, long mandateId) {
        validateOwnerId(ownerId);
        if (mandateId <= 0) {
            throw new IllegalArgumentException("Invalid owner or mandate ID");
        }
    }

    private void validateOwnerId(long ownerId) {
        if (ownerId <= 0) {
            throw new IllegalArgumentException("Invalid owner ID");
        }
    }

    private void requirePair(Proprietaire owner, MandatGestion mandate) {
        if (owner == null || mandate == null || !Objects.equals(
                mandate.getProprietaire().getId(), owner.getId())) {
            throw new EntityNotFoundException("Owner mandate not found");
        }
    }

    private void requireExclusivePortfolio(long ownerId) {
        List<Long> managerIds = managerAccess.accessibleManagerIds();
        long total = entityManager.createQuery(
                        "SELECT COUNT(b) FROM Bien b WHERE b.proprietaire.id = :ownerId", Long.class)
                .setParameter("ownerId", ownerId).getSingleResult();
        long direct = entityManager.createQuery("""
                        SELECT COUNT(b) FROM Bien b
                        WHERE b.proprietaire.id = :ownerId AND b.gestionnaire.id IN :managerIds
                        """, Long.class)
                .setParameter("ownerId", ownerId)
                .setParameter("managerIds", managerIds)
                .getSingleResult();
        if (total == 0 || direct != total) {
            throw new SecurityException("Owner is not exclusive to the manager portfolio");
        }
    }

    private OwnerMandateDetailsDto details(Proprietaire owner, MandatGestion mandate) {
        return RoleFieldFilter.ownerMandateForRole(new OwnerMandateDetailsDto(owner.getId(), mandate.getId(),
                owner.getNom(), owner.getPrenom(), owner.getEmail(), owner.getTelephone(),
                owner.getIban(), owner.getAdresse(), mandate.getReference(),
                mandate.getTauxHonoraires(), mandate.getDateDebut(), mandate.getDateFin(),
                mandate.getStatut()), "GESTIONNAIRE");
    }

    private void validate(OwnerMandateCreateRequest request) {
        required(request.nom(), 100, "Owner last name");
        required(request.prenom(), 100, "Owner first name");
        required(request.email(), 150, "Owner email");
        optional(request.telephone(), 30, "Phone");
        optional(request.iban(), 64, "IBAN");
        optional(request.adresse(), 255, "Address");
        if (!request.email().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new IllegalArgumentException("Invalid owner email");
        }
        validateMandate(request.mandatReference(), request.tauxHonoraires(),
                request.dateDebut(), request.dateFin());
    }

    private void validateMandate(String reference, BigDecimal rate,
                                 LocalDate start, LocalDate end) {
        required(reference, 50, "Mandate reference");
        if (rate == null || rate.signum() < 0 || rate.compareTo(new BigDecimal("100")) > 0
                || rate.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Invalid management fee percentage");
        }
        if (start == null || end == null || end.isBefore(start)) {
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
