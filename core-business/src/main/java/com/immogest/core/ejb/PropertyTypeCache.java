package com.immogest.core.ejb;

import com.immogest.core.dto.PropertyTypeDto;
import com.immogest.core.entity.TypeBien;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.security.PermitAll;
import jakarta.ejb.Lock;
import jakarta.ejb.LockType;
import jakarta.ejb.Schedule;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.List;

/** E1-11: immutable snapshot of the small property-type reference table. */
@Singleton
@Startup
@PermitAll
public class PropertyTypeCache {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    private List<PropertyTypeDto> types = List.of();

    @PostConstruct
    private void initialize() {
        load();
    }

    @Lock(LockType.READ)
    public List<PropertyTypeDto> list() {
        return types;
    }

    /** Picks up reference-table changes made outside the core application. */
    @Schedule(hour = "*", minute = "*/15", second = "0", persistent = false)
    @Lock(LockType.WRITE)
    public void refresh() {
        load();
    }

    private void load() {
        List<PropertyTypeDto> snapshot = entityManager.createQuery(
                        "SELECT t FROM TypeBien t ORDER BY t.code", TypeBien.class)
                .getResultStream()
                .map(t -> new PropertyTypeDto(t.getId(), t.getCode(), t.getLibelle()))
                .toList();
        types = List.copyOf(snapshot);
    }
}
