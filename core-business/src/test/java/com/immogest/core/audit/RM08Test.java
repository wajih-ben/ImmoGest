package com.immogest.core.audit;

import com.immogest.core.dto.ApplicationDto;
import com.immogest.core.dto.LeaseDetailsDto;
import com.immogest.core.dto.AssignmentDto;
import com.immogest.core.ejb.ApplicationDraftService;
import com.immogest.core.ejb.ApplicationOverrideService;
import com.immogest.core.ejb.LeaseQueryService;
import com.immogest.core.ejb.PropertyAssignmentService;
import com.immogest.core.entity.JournalAudit;
import jakarta.ejb.SessionContext;
import jakarta.interceptor.InvocationContext;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * RM-08 : Verification de l'intercepteur d'audit automatique sur Candidature et Bail.
 */
class RM08Test {

    @Test
    void recordsLectureOnBailInJournalAudit() throws Exception {
        EntityManager em = mock(EntityManager.class);
        SessionContext ctx = mock(SessionContext.class);
        when(ctx.getCallerPrincipal()).thenReturn(() -> "mgr_amine");
        AuditInterceptor interceptor = new AuditInterceptor(em, ctx);

        InvocationContext inv = mock(InvocationContext.class);
        Method method = LeaseQueryService.class.getMethod("get", long.class);
        when(inv.getMethod()).thenReturn(method);
        when(inv.getTarget()).thenReturn(new LeaseQueryService());
        when(inv.getParameters()).thenReturn(new Object[]{42L});
        LeaseDetailsDto dto = new LeaseDetailsDto(
                42L, "BAIL-42", 10L, 5L, 88L,
                LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1),
                new BigDecimal("4500.00"), new BigDecimal("300.00"), new BigDecimal("4500.00"),
                new BigDecimal("2.00"), "ACTIF", 1
        );
        when(inv.proceed()).thenReturn(dto);

        Object result = interceptor.audit(inv);
        assertEquals(dto, result);

        ArgumentCaptor<JournalAudit> captor = ArgumentCaptor.forClass(JournalAudit.class);
        verify(em).persist(captor.capture());
        JournalAudit entry = captor.getValue();
        assertEquals("mgr_amine", entry.getUtilisateurLogin());
        assertEquals("LECTURE", entry.getAction());
        assertEquals("BAIL", entry.getEntite());
        assertEquals(42L, entry.getEntiteId());
        assertEquals("internal", entry.getAdresseIp());
    }

    @Test
    void recordsModificationOnCandidatureInJournalAudit() throws Exception {
        EntityManager em = mock(EntityManager.class);
        SessionContext ctx = mock(SessionContext.class);
        when(ctx.getCallerPrincipal()).thenReturn(() -> "mgr_sara");
        AuditInterceptor interceptor = new AuditInterceptor(em, ctx);

        InvocationContext inv = mock(InvocationContext.class);
        Method method = ApplicationOverrideService.class.getMethod("force", long.class, String.class);
        when(inv.getMethod()).thenReturn(method);
        when(inv.getTarget()).thenReturn(new ApplicationOverrideService());
        when(inv.getParameters()).thenReturn(new Object[]{77L, "Garant bancaire"});
        ApplicationDto dto = new ApplicationDto(
                77L, 10L, 88L, new BigDecimal("9000.00"), false, "FORCEE"
        );
        when(inv.proceed()).thenReturn(dto);

        interceptor.audit(inv);

        ArgumentCaptor<JournalAudit> captor = ArgumentCaptor.forClass(JournalAudit.class);
        verify(em).persist(captor.capture());
        JournalAudit entry = captor.getValue();
        assertEquals("mgr_sara", entry.getUtilisateurLogin());
        assertEquals("MODIFICATION", entry.getAction());
        assertEquals("CANDIDATURE", entry.getEntite());
        assertEquals(77L, entry.getEntiteId());
    }

    @Test
    void recordsAccesRefuseWhenSecurityExceptionThrown() throws Exception {
        EntityManager em = mock(EntityManager.class);
        SessionContext ctx = mock(SessionContext.class);
        when(ctx.getCallerPrincipal()).thenReturn(() -> "intrus");
        AuditInterceptor interceptor = new AuditInterceptor(em, ctx);

        InvocationContext inv = mock(InvocationContext.class);
        Method method = LeaseQueryService.class.getMethod("get", long.class);
        when(inv.getMethod()).thenReturn(method);
        when(inv.getTarget()).thenReturn(new LeaseQueryService());
        when(inv.getParameters()).thenReturn(new Object[]{99L});
        when(inv.proceed()).thenThrow(new SecurityException("Outside portfolio"));

        assertThrows(SecurityException.class, () -> interceptor.audit(inv));

        ArgumentCaptor<JournalAudit> captor = ArgumentCaptor.forClass(JournalAudit.class);
        verify(em).persist(captor.capture());
        JournalAudit entry = captor.getValue();
        assertEquals("ACCES_REFUSE", entry.getAction());
        assertEquals("BAIL", entry.getEntite());
        assertEquals(99L, entry.getEntiteId());
        assertNotNull(entry.getDetails());
    }

    @Test
    void lectureUsesDurableTrailWithRealClientIp() throws Exception {
        EntityManager em = mock(EntityManager.class);
        SessionContext ctx = mock(SessionContext.class);
        when(ctx.getCallerPrincipal()).thenReturn(() -> "mgr_amine");
        AuditTrailService trail = mock(AuditTrailService.class);
        AuditInterceptor interceptor = new AuditInterceptor(em, ctx, trail);

        InvocationContext inv = mock(InvocationContext.class);
        when(inv.getMethod()).thenReturn(LeaseQueryService.class.getMethod("get", long.class));
        when(inv.getTarget()).thenReturn(new LeaseQueryService());
        when(inv.getParameters()).thenReturn(new Object[]{42L});
        when(inv.proceed()).thenReturn(new LeaseDetailsDto(
                42L, "BAIL-42", 10L, 5L, 88L,
                LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1),
                new BigDecimal("4500.00"), new BigDecimal("300.00"), new BigDecimal("4500.00"),
                new BigDecimal("2.00"), "ACTIF", 1));

        AuditRequestContext.setClientIp("192.0.2.10");
        try {
            interceptor.audit(inv);
        } finally {
            AuditRequestContext.clear();
        }

        // Lecture : trace en transaction separee (REQUIRES_NEW), pas de persist local.
        verify(trail).record("mgr_amine", "LECTURE", "BAIL", 42L,
                "LeaseQueryService.get", "192.0.2.10");
        verify(em, never()).persist(any());
    }

    @Test
    void creationRecordsCandidatureIdFromResultNotBienId() throws Exception {
        EntityManager em = mock(EntityManager.class);
        SessionContext ctx = mock(SessionContext.class);
        when(ctx.getCallerPrincipal()).thenReturn(() -> "locataire_1");
        AuditInterceptor interceptor = new AuditInterceptor(em, ctx);

        InvocationContext inv = mock(InvocationContext.class);
        when(inv.getMethod()).thenReturn(
                ApplicationDraftService.class.getMethod("start", long.class, BigDecimal.class));
        when(inv.getTarget()).thenReturn(new ApplicationDraftService());
        when(inv.getParameters()).thenReturn(new Object[]{10L, new BigDecimal("9000.00")});
        when(inv.proceed()).thenReturn(new ApplicationDto(
                77L, 10L, 88L, new BigDecimal("9000.00"), false, "BROUILLON"));

        interceptor.audit(inv);

        ArgumentCaptor<JournalAudit> captor = ArgumentCaptor.forClass(JournalAudit.class);
        verify(em).persist(captor.capture());
        assertEquals("CREATION", captor.getValue().getAction());
        assertEquals("CANDIDATURE", captor.getValue().getEntite());
        assertEquals(77L, captor.getValue().getEntiteId());
    }

    @Test
    void assignmentRecordsCandidatureModificationFromResult() throws Exception {
        EntityManager em = mock(EntityManager.class);
        SessionContext ctx = mock(SessionContext.class);
        when(ctx.getCallerPrincipal()).thenReturn(() -> "mgr_sara");
        AuditInterceptor interceptor = new AuditInterceptor(em, ctx);

        InvocationContext inv = mock(InvocationContext.class);
        Method method = PropertyAssignmentService.class.getMethod(
                "assign", long.class, long.class, int.class);
        when(inv.getMethod()).thenReturn(method);
        when(inv.getTarget()).thenReturn(new PropertyAssignmentService());
        when(inv.getParameters()).thenReturn(new Object[]{2L, 9L, 0});
        when(inv.proceed()).thenReturn(new AssignmentDto(
                2L, 9L, 4L, LocalDateTime.of(2026, 12, 31, 12, 0), 1));

        interceptor.audit(inv);

        ArgumentCaptor<JournalAudit> captor = ArgumentCaptor.forClass(JournalAudit.class);
        verify(em).persist(captor.capture());
        JournalAudit entry = captor.getValue();
        assertEquals("mgr_sara", entry.getUtilisateurLogin());
        assertEquals("MODIFICATION", entry.getAction());
        assertEquals("CANDIDATURE", entry.getEntite());
        assertEquals(9L, entry.getEntiteId());
        assertEquals("PropertyAssignmentService.assign", entry.getDetails());
    }

    @Test
    void closeIsNotAudited() throws Exception {
        EntityManager em = mock(EntityManager.class);
        SessionContext ctx = mock(SessionContext.class);
        AuditInterceptor interceptor = new AuditInterceptor(em, ctx);

        InvocationContext inv = mock(InvocationContext.class);
        when(inv.getMethod()).thenReturn(ApplicationDraftService.class.getMethod("close"));
        when(inv.getTarget()).thenReturn(new ApplicationDraftService());
        when(inv.proceed()).thenReturn(null);

        interceptor.audit(inv);

        verify(em, never()).persist(any());
    }

    @Test
    void journalAuditIsInsertOnlyInVersionedSchema() throws Exception {
        // RM-08 (0.82) : le schema versionne doit garder le trigger qui rejette
        // UPDATE et DELETE sur journal_audit. La preuve reelle contre Neon
        // (UPDATE/DELETE rejetes, comptes inchanges) a ete executee le 2026-12-27
        // via scripts/neon-apply-sql.ps1 sur une ligne de test identifiee.
        java.nio.file.Path schema = java.nio.file.Path.of(
                "..", "security-devops", "db", "01-immogest-core.sql");
        String sql = java.nio.file.Files.readString(schema);
        org.junit.jupiter.api.Assertions.assertTrue(
                sql.contains("BEFORE UPDATE OR DELETE ON journal_audit"),
                "trigger insert-only journal_audit absent du schema");
        org.junit.jupiter.api.Assertions.assertTrue(
                sql.contains("fn_prevent_audit_mutation"),
                "fonction fn_prevent_audit_mutation absente du schema");
    }
}
