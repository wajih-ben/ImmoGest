package com.immogest.core.ejb;

import com.immogest.core.dto.PropertyHistoryEntryDto;
import com.immogest.core.entity.Bail;
import com.immogest.core.entity.Bien;
import com.immogest.core.entity.EtatDesLieux;
import com.immogest.core.integration.PropertyHistoryIntegrationClient;
import com.immogest.core.repository.BienRepository;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.PersistenceContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** F-03 core-owned property history; other services provide their own entries. */
@Stateless
@RolesAllowed("GESTIONNAIRE")
@TransactionAttribute(TransactionAttributeType.SUPPORTS)
public class PropertyHistoryService {
    @EJB
    private BienRepository repository;

    @EJB
    private ManagerAccess managerAccess;

    @EJB
    private PropertyHistoryIntegrationClient integrations;

    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    public PropertyHistoryService() {
    }

    PropertyHistoryService(BienRepository repository, ManagerAccess managerAccess,
                           EntityManager entityManager) {
        this.repository = repository;
        this.managerAccess = managerAccess;
        this.entityManager = entityManager;
    }

    public List<PropertyHistoryEntryDto> coreHistory(long bienId) {
        if (bienId <= 0) {
            throw new IllegalArgumentException("Invalid property ID");
        }
        Bien bien = repository.findById(bienId)
                .orElseThrow(() -> new EntityNotFoundException("Property not found"));
        managerAccess.requireDirectPortfolio(bien);

        List<PropertyHistoryEntryDto> events = new ArrayList<>();
        entityManager.createQuery("SELECT b FROM Bail b WHERE b.bien.id = :bienId", Bail.class)
                .setParameter("bienId", bienId).getResultList()
                .forEach(b -> events.add(new PropertyHistoryEntryDto("BAIL", b.getId(),
                        b.getDateDebut(), b.getReference(), b.getStatut())));
        entityManager.createQuery("""
                        SELECT e FROM EtatDesLieux e WHERE e.bail.bien.id = :bienId
                        """, EtatDesLieux.class)
                .setParameter("bienId", bienId).getResultList()
                .forEach(e -> events.add(new PropertyHistoryEntryDto("ETAT_DES_LIEUX",
                        e.getId(), e.getDateEdl(), e.getTypeEdl(), null)));
        events.sort(Comparator.comparing(PropertyHistoryEntryDto::date).reversed()
                .thenComparing(PropertyHistoryEntryDto::type)
                .thenComparing(PropertyHistoryEntryDto::entityId));
        return List.copyOf(events);
    }

    /** Returns the most recent entries across core, maintenance, incident and rent services. */
    public List<PropertyHistoryEntryDto> recentHistory(long bienId, int limit,
                                                        String clerkJwt, String correlationId) {
        if (limit < 1 || limit > 100) {
            throw new IllegalArgumentException("History limit must be between 1 and 100");
        }
        // The portfolio check precedes every request to E3.
        List<PropertyHistoryEntryDto> events = new ArrayList<>(coreHistory(bienId));
        String correlation = correlationId == null || correlationId.isBlank()
                ? UUID.randomUUID().toString() : correlationId;
        events.addAll(integrations.interventions(bienId, limit, clerkJwt, correlation));
        events.addAll(integrations.incidents(bienId, limit, clerkJwt, correlation));
        List<Long> leaseIds = entityManager.createQuery(
                        "SELECT b.id FROM Bail b WHERE b.bien.id = :bienId", Long.class)
                .setParameter("bienId", bienId).getResultList();
        for (Long leaseId : leaseIds) {
            // The current rent API filters by bailId rather than bienId.
            events.addAll(integrations.rents(leaseId, limit, clerkJwt, correlation));
        }
        events.sort(Comparator.comparing(PropertyHistoryEntryDto::date).reversed()
                .thenComparing(PropertyHistoryEntryDto::type)
                .thenComparing(PropertyHistoryEntryDto::entityId));
        return List.copyOf(events.subList(0, Math.min(limit, events.size())));
    }
}
