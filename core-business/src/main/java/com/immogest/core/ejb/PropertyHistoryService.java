package com.immogest.core.ejb;

import com.immogest.core.dto.PropertyHistoryEntryDto;
import com.immogest.core.entity.Bail;
import com.immogest.core.entity.Bien;
import com.immogest.core.entity.EtatDesLieux;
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

/** F-03 core-owned property history; other services provide their own entries. */
@Stateless
@RolesAllowed("GESTIONNAIRE")
@TransactionAttribute(TransactionAttributeType.SUPPORTS)
public class PropertyHistoryService {
    @EJB
    private BienRepository repository;

    @EJB
    private ManagerAccess managerAccess;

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
}
