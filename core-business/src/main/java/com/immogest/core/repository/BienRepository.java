package com.immogest.core.repository;

import com.immogest.core.entity.Bien;
import com.immogest.core.entity.TypeBien;
import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Internal persistence component. Access checks and DTO mapping belong in the business service. */
@Stateless
public class BienRepository {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    public BienRepository() {
    }

    BienRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public Optional<Bien> findById(long id) {
        return Optional.ofNullable(entityManager.find(Bien.class, id));
    }

    public Optional<Bien> findByReference(String reference) {
        return entityManager.createNamedQuery("Bien.findByReference", Bien.class)
                .setParameter("reference", reference)
                .getResultStream()
                .findFirst();
    }

    public void persist(Bien bien) {
        entityManager.persist(bien);
    }

    public boolean ownerHasPropertyOutsidePortfolio(long ownerId, Long managerId) {
        return ownerHasPropertyOutsidePortfolio(ownerId, List.of(managerId));
    }

    /** 0.79: outside means outside own + actively delegated portfolios. */
    public boolean ownerHasPropertyOutsidePortfolio(long ownerId,
                                                    java.util.Collection<Long> managerIds) {
        return entityManager.createQuery("""
                        SELECT COUNT(b) FROM Bien b
                        WHERE b.proprietaire.id = :ownerId AND b.gestionnaire.id NOT IN :managerIds
                        """, Long.class)
                .setParameter("ownerId", ownerId)
                .setParameter("managerIds", managerIds)
                .getSingleResult() > 0;
    }

    public boolean ownerHasAnyProperty(long ownerId) {
        return entityManager.createQuery(
                        "SELECT COUNT(b) FROM Bien b WHERE b.proprietaire.id = :ownerId", Long.class)
                .setParameter("ownerId", ownerId)
                .getSingleResult() > 0;
    }

    public BienPage search(BienSearchFilter filter) {
        CriteriaBuilder builder = entityManager.getCriteriaBuilder();

        CriteriaQuery<Bien> selection = builder.createQuery(Bien.class);
        Root<Bien> bien = selection.from(Bien.class);
        // The public DTO always reads the type code. Fetch this to-one association in
        // the paginated query instead of issuing an extra query for each distinct type.
        bien.fetch("typeBien", jakarta.persistence.criteria.JoinType.LEFT);
        selection.select(bien).where(predicates(builder, bien, filter))
                .orderBy(builder.asc(bien.get("id")));
        TypedQuery<Bien> pageQuery = entityManager.createQuery(selection);
        pageQuery.setFirstResult(Math.multiplyExact(filter.page(), filter.pageSize()));
        pageQuery.setMaxResults(filter.pageSize());
        List<Bien> items = pageQuery.getResultList();

        CriteriaQuery<Long> countQuery = builder.createQuery(Long.class);
        Root<Bien> countedBien = countQuery.from(Bien.class);
        countQuery.select(builder.count(countedBien))
                .where(predicates(builder, countedBien, filter));
        long total = entityManager.createQuery(countQuery).getSingleResult();

        return new BienPage(items, total, filter.page(), filter.pageSize());
    }

    private Predicate[] predicates(CriteriaBuilder builder, Root<Bien> bien, BienSearchFilter filter) {
        List<Predicate> result = new ArrayList<>();
        if (hasText(filter.ville())) {
            result.add(builder.equal(builder.lower(bien.get("adresse").get("ville")), normalize(filter.ville())));
        }
        if (hasText(filter.quartier())) {
            result.add(builder.equal(builder.lower(bien.get("adresse").get("quartier")), normalize(filter.quartier())));
        }
        if (hasText(filter.typeCode())) {
            Join<Bien, TypeBien> typeBien = bien.join("typeBien");
            result.add(builder.equal(builder.lower(typeBien.get("code")), normalize(filter.typeCode())));
        }
        if (filter.surfaceMin() != null) {
            result.add(builder.ge(bien.get("surface"), filter.surfaceMin()));
        }
        if (filter.surfaceMax() != null) {
            result.add(builder.le(bien.get("surface"), filter.surfaceMax()));
        }
        if (filter.loyerMin() != null) {
            result.add(builder.ge(bien.get("loyerBase"), filter.loyerMin()));
        }
        if (filter.loyerMax() != null) {
            result.add(builder.le(bien.get("loyerBase"), filter.loyerMax()));
        }
        if (hasText(filter.statut())) {
            result.add(builder.equal(bien.get("statut"), filter.statut().trim().toUpperCase(Locale.ROOT)));
        }
        return result.toArray(Predicate[]::new);
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String normalize(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }
}
