package com.immogest.core.ejb;

import com.immogest.core.entity.Bail;
import com.immogest.core.entity.Bien;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RM06Test {
    private final EntityManager entityManager = mock(EntityManager.class);
    private final ManagerAccess access = mock(ManagerAccess.class);
    private final Bail lease = mock(Bail.class);
    private final Bien bien = mock(Bien.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC);
    private final LeaseRevisionService service = new LeaseRevisionService(entityManager, access, clock);

    @BeforeEach
    void setup() {
        when(entityManager.find(Bail.class, 5L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(lease);
        when(lease.getBien()).thenReturn(bien);
        when(lease.getVersion()).thenReturn(2);
        when(lease.getStatut()).thenReturn("ACTIF");
        when(lease.getDateDebut()).thenReturn(LocalDate.of(2024, 6, 1));
        when(lease.getDateFin()).thenReturn(LocalDate.of(2028, 5, 31));
        when(lease.getIndiceRevision()).thenReturn(new BigDecimal("3.000"));
        when(lease.getLoyerMensuel()).thenReturn(new BigDecimal("3000.00"));
    }

    @Test
    void acceptsExactPercentageCapAfterOneYear() {
        var result = service.revise(5L, 2, LocalDate.of(2026, 6, 1),
                new BigDecimal("3090.00"));

        assertEquals(new BigDecimal("3090.00"), result.newRent());
        verify(lease).setLoyerMensuel(new BigDecimal("3090.00"));
        verify(lease).setDerniereRevision(LocalDate.of(2026, 6, 1));
        verify(entityManager).flush();
    }

    @Test
    void rejectsAmountAboveAgreedCap() {
        assertThrows(IllegalStateException.class, () -> service.revise(5L, 2,
                LocalDate.of(2026, 6, 1), new BigDecimal("3090.01")));

        verify(lease, never()).setLoyerMensuel(new BigDecimal("3090.01"));
    }

    @Test
    void rollingYearStartsAtLastRevisionNotJanuary() {
        when(lease.getDerniereRevision()).thenReturn(LocalDate.of(2025, 12, 1));

        assertThrows(IllegalStateException.class, () -> service.revise(5L, 2,
                LocalDate.of(2026, 6, 1), new BigDecimal("3050.00")));
    }

    @Test
    void rejectsFutureDatedRevision() {
        assertThrows(IllegalStateException.class, () -> service.revise(5L, 2,
                LocalDate.of(2026, 7, 2), new BigDecimal("3050.00")));
    }
}
