package com.immogest.core.ejb;

import com.immogest.core.dto.BienCreateRequest;
import com.immogest.core.dto.BienDetailsDto;
import com.immogest.core.dto.RoleFieldFilter;
import com.immogest.core.dto.BienUpdateRequest;
import com.immogest.core.entity.Adresse;
import com.immogest.core.entity.Appartement;
import com.immogest.core.entity.Bien;
import com.immogest.core.entity.LocalCommercial;
import com.immogest.core.entity.Maison;
import com.immogest.core.entity.MandatGestion;
import com.immogest.core.entity.Proprietaire;
import com.immogest.core.entity.Residence;
import com.immogest.core.entity.TypeBien;
import com.immogest.core.entity.Utilisateur;
import com.immogest.core.repository.BienRepository;
import jakarta.annotation.security.RolesAllowed;
import jakarta.annotation.Resource;
import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.LockModeType;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.TransactionSynchronizationRegistry;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Objects;

/** F-01 commands. E2 calls these EJB methods, never passes JPA entities. */
@Stateless
@RolesAllowed("GESTIONNAIRE")
@TransactionAttribute(TransactionAttributeType.REQUIRED)
public class BienManagementService {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @EJB
    private BienRepository repository;

    @EJB
    private ManagerAccess managerAccess;

    @Resource
    private TransactionSynchronizationRegistry transactions;

    public BienManagementService() {
    }

    BienManagementService(EntityManager entityManager, BienRepository repository, ManagerAccess managerAccess) {
        this.entityManager = entityManager;
        this.repository = repository;
        this.managerAccess = managerAccess;
    }

    public Long create(BienCreateRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Property details are required");
        }
        if (request.reference() == null || request.reference().isBlank()
                || request.reference().trim().length() > 50) {
            throw new IllegalArgumentException("Property reference is required");
        }
        validateDetails(request.rue(), request.ville(), request.quartier(), request.codePostal(),
                request.surface(), request.nbPieces(), request.loyerBase(), request.charges());
        if (request.proprietaireId() == null) {
            throw new IllegalArgumentException("Owner is required");
        }
        if (repository.findByReference(request.reference().trim()).isPresent()) {
            throw new IllegalArgumentException("Property reference already exists");
        }

        Utilisateur manager = managerAccess.current();
        Proprietaire owner = required(Proprietaire.class, request.proprietaireId());
        entityManager.lock(owner, LockModeType.PESSIMISTIC_WRITE);
        if (!repository.ownerHasAnyProperty(request.proprietaireId())
                && !OwnerCreationClaim.matches(transactions, request.proprietaireId(), manager.getId())) {
            throw new SecurityException("An owner's first property must be created atomically with the owner");
        }
        if (repository.ownerHasPropertyOutsidePortfolio(request.proprietaireId(), manager.getId())) {
            throw new SecurityException("Owner belongs to another manager portfolio");
        }
        Bien bien = newSubtype(request);
        bien.setReference(request.reference().trim());
        bien.setProprietaire(owner);
        bien.setGestionnaire(manager);
        bien.setAdresse(address(request.rue(), request.ville(), request.quartier(), request.codePostal()));
        bien.setSurface(request.surface());
        bien.setNbPieces(request.nbPieces());
        bien.setLoyerBase(request.loyerBase());
        bien.setCharges(request.charges());
        if (request.mandatId() != null) {
            MandatGestion mandate = required(MandatGestion.class, request.mandatId(),
                    LockModeType.PESSIMISTIC_READ);
            if (!Objects.equals(mandate.getProprietaire().getId(), owner.getId())) {
                throw new IllegalArgumentException("Mandate belongs to another owner");
            }
            bien.setMandat(mandate);
        }
        if (request.typeBienId() != null) {
            bien.setTypeBien(required(TypeBien.class, request.typeBienId()));
        }
        if (request.residenceId() != null) {
            bien.setResidence(required(Residence.class, request.residenceId()));
        }
        repository.persist(bien);
        entityManager.flush();
        return bien.getId();
    }

    public BienDetailsDto get(long id) {
        if (id <= 0) {
            throw new IllegalArgumentException("Invalid property ID");
        }
        Bien bien = repository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Property not found"));
        managerAccess.requireDirectPortfolio(bien);
        String type;
        if (bien instanceof Appartement) {
            type = "APPARTEMENT";
        } else if (bien instanceof Maison) {
            type = "MAISON";
        } else if (bien instanceof LocalCommercial) {
            type = "LOCAL";
        } else {
            throw new IllegalStateException("Unknown property subtype");
        }
        // S-08 : vue gestionnaire du portefeuille, champs internes visibles.
        return RoleFieldFilter.bienDetailsForRole(new BienDetailsDto(bien.getId(), bien.getReference(), type,
                bien.getProprietaire().getId(),
                bien.getMandat() == null ? null : bien.getMandat().getId(),
                bien.getTypeBien() == null ? null : bien.getTypeBien().getId(),
                bien.getResidence() == null ? null : bien.getResidence().getId(),
                bien.getAdresse().getRue(), bien.getAdresse().getVille(),
                bien.getAdresse().getQuartier(), bien.getAdresse().getCodePostal(),
                bien.getSurface(), bien.getNbPieces(), bien.getLoyerBase(),
                bien.getCharges(), bien.getStatut(), bien.getVersion(),
                bien instanceof Appartement apartment ? apartment.getEtage() : null,
                bien instanceof Appartement apartment ? apartment.getAscenseur() : null,
                bien instanceof Appartement apartment ? apartment.getBalcon() : null,
                bien instanceof Maison house ? house.getSurfaceJardin() : null,
                bien instanceof Maison house ? house.getGarage() : null,
                bien instanceof LocalCommercial commercial ? commercial.getActiviteAutorisee() : null,
                bien instanceof LocalCommercial commercial ? commercial.getVitrine() : null), "GESTIONNAIRE");
    }

    public void update(long id, BienUpdateRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Property details are required");
        }
        validateDetails(request.rue(), request.ville(), request.quartier(), request.codePostal(),
                request.surface(), request.nbPieces(), request.loyerBase(), request.charges());
        Bien bien = ownedAvailableBien(id, request.expectedVersion());
        bien.setAdresse(address(request.rue(), request.ville(), request.quartier(), request.codePostal()));
        bien.setSurface(request.surface());
        bien.setNbPieces(request.nbPieces());
        bien.setLoyerBase(request.loyerBase());
        bien.setCharges(request.charges());
    }

    public void archive(long id, int expectedVersion) {
        Bien bien = ownedAvailableBien(id, expectedVersion);
        bien.setStatut("ARCHIVE");
    }

    private Bien ownedAvailableBien(long id, Integer expectedVersion) {
        Bien bien = repository.findById(id).orElseThrow(() -> new EntityNotFoundException("Property not found"));
        managerAccess.requireDirectPortfolio(bien);
        if (!"DISPONIBLE".equals(bien.getStatut())) {
            throw new IllegalStateException("Only available properties can be changed");
        }
        if (expectedVersion == null || !expectedVersion.equals(bien.getVersion())) {
            throw new OptimisticLockException("Property changed since it was loaded");
        }
        return bien;
    }

    private <T> T required(Class<T> type, Long id) {
        T value = entityManager.find(type, id);
        if (value == null) {
            throw new EntityNotFoundException(type.getSimpleName() + " not found");
        }
        return value;
    }

    private <T> T required(Class<T> type, Long id, LockModeType lockMode) {
        T value = entityManager.find(type, id, lockMode);
        if (value == null) {
            throw new EntityNotFoundException(type.getSimpleName() + " not found");
        }
        return value;
    }

    private Bien newSubtype(BienCreateRequest request) {
        if (request.type() == null) {
            throw new IllegalArgumentException("Property type is required");
        }
        return switch (request.type().trim().toUpperCase(Locale.ROOT)) {
            case "APPARTEMENT" -> {
                Appartement value = new Appartement();
                value.setEtage(request.etage());
                value.setAscenseur(Boolean.TRUE.equals(request.ascenseur()));
                value.setBalcon(Boolean.TRUE.equals(request.balcon()));
                yield value;
            }
            case "MAISON" -> {
                if (request.surfaceJardin() != null && !validDecimal(request.surfaceJardin(), 8, false)) {
                    throw new IllegalArgumentException("Invalid garden area");
                }
                Maison value = new Maison();
                value.setSurfaceJardin(request.surfaceJardin());
                value.setGarage(Boolean.TRUE.equals(request.garage()));
                yield value;
            }
            case "LOCAL" -> {
                if (request.activiteAutorisee() != null
                        && request.activiteAutorisee().trim().length() > 150) {
                    throw new IllegalArgumentException("Authorized activity is too long");
                }
                LocalCommercial value = new LocalCommercial();
                value.setActiviteAutorisee(request.activiteAutorisee());
                value.setVitrine(Boolean.TRUE.equals(request.vitrine()));
                yield value;
            }
            default -> throw new IllegalArgumentException("Unknown property type");
        };
    }

    private Adresse address(String rue, String ville, String quartier, String codePostal) {
        Adresse address = new Adresse();
        address.setRue(rue.trim());
        address.setVille(ville.trim());
        address.setQuartier(quartier == null ? null : quartier.trim());
        address.setCodePostal(codePostal == null ? null : codePostal.trim());
        return address;
    }

    private void validateDetails(String rue, String ville, String quartier, String codePostal,
                                 BigDecimal surface,
                                 Integer rooms, BigDecimal rent, BigDecimal charges) {
        if (rue == null || rue.isBlank() || rue.trim().length() > 255
                || ville == null || ville.isBlank() || ville.trim().length() > 100
                || quartier != null && quartier.trim().length() > 100
                || codePostal != null && codePostal.trim().length() > 20) {
            throw new IllegalArgumentException("Address is required");
        }
        if (!validDecimal(surface, 8, true) || rooms == null || rooms <= 0
                || !validDecimal(rent, 10, true) || !validDecimal(charges, 10, false)) {
            throw new IllegalArgumentException("Invalid area, room count or amount");
        }
    }

    private boolean validDecimal(BigDecimal value, int integerDigits, boolean strictlyPositive) {
        return value != null && (strictlyPositive ? value.signum() > 0 : value.signum() >= 0)
                && value.scale() <= 2
                && value.precision() - value.scale() <= integerDigits;
    }
}
