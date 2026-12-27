package com.immogest.core.ejb;

import com.immogest.core.dto.ApplicationDto;
import com.immogest.core.dto.LeaseDetailsDto;
import com.immogest.core.dto.LeaseDto;
import com.immogest.core.entity.Appartement;
import com.immogest.core.entity.Bail;
import com.immogest.core.entity.Bien;
import com.immogest.core.entity.Candidat;
import com.immogest.core.entity.Candidature;
import com.immogest.core.entity.Proprietaire;
import com.immogest.core.entity.Utilisateur;
import com.immogest.core.jms.BusinessEventPublisher;
import com.immogest.core.jms.RentEligibilityListener;
import jakarta.jms.Message;
import jakarta.jms.TextMessage;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CoreServiceCoverageTest {

    @Test
    void rentEligibilityListenerUpdatesCandidateBlockFlag() throws Exception {
        EntityManager em = mock(EntityManager.class);
        Candidat candidat = new Candidat();
        setId(candidat, 88L);
        candidat.setBloqueImpayes(false);
        when(em.find(Candidat.class, 88L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(candidat);

        RentEligibilityListener listener = new RentEligibilityListener();
        setField(listener, "entityManager", em);

        TextMessage blockMsg = mock(TextMessage.class);
        when(blockMsg.getText()).thenReturn("""
                {"eventId":"e1","eventType":"RecouvrementOuvert","schemaVersion":1,
                 "payload":{"locataireId":88,"bailId":42,"bloqueImpayes":true}}
                """);
        listener.onMessage(blockMsg);
        assertTrue(candidat.getBloqueImpayes());

        TextMessage unblockMsg = mock(TextMessage.class);
        when(unblockMsg.getText()).thenReturn("""
                {"eventId":"e2","eventType":"EligibiliteModifiee","schemaVersion":1,
                 "payload":{"locataireId":88,"bloqueImpayes":false}}
                """);
        listener.onMessage(unblockMsg);
        assertFalse(candidat.getBloqueImpayes());

        TextMessage unrelatedMsg = mock(TextMessage.class);
        when(unrelatedMsg.getText()).thenReturn("""
                {"eventId":"e3","eventType":"BailSigne","schemaVersion":1,"payload":{}}
                """);
        listener.onMessage(unrelatedMsg);

        assertThrows(IllegalArgumentException.class, () -> listener.onMessage(mock(Message.class)));
    }

    @Test
    @SuppressWarnings("unchecked")
    void applicationOverrideServiceForcesBlockedCandidature() throws Exception {
        EntityManager em = mock(EntityManager.class);
        ManagerAccess access = mock(ManagerAccess.class);
        BusinessEventPublisher publisher = mock(BusinessEventPublisher.class);

        Utilisateur mgr = new Utilisateur();
        setId(mgr, 7L);
        when(access.current()).thenReturn(mgr);

        Proprietaire owner = new Proprietaire();
        setId(owner, 15L);

        Appartement bien = new Appartement();
        setId(bien, 10L);
        bien.setStatut("DISPONIBLE");
        bien.setLoyerBase(new BigDecimal("5000.00"));
        bien.setProprietaire(owner);

        Candidat candidat = new Candidat();
        setId(candidat, 88L);
        candidat.setBloqueImpayes(false);

        Candidature app = new Candidature();
        setId(app, 5L);
        app.setBien(bien);
        app.setCandidat(candidat);
        app.setStatut("BLOQUEE_SOLVABILITE");
        app.setRevenusFoyer(new BigDecimal("9000.00"));
        app.setAGarant(false);

        TypedQuery<Long> q = mock(TypedQuery.class);
        when(em.createQuery(anyString(), eq(Long.class))).thenReturn(q);
        when(q.setParameter("id", 5L)).thenReturn(q);
        when(q.getResultList()).thenReturn(List.of(10L));
        when(em.find(Bien.class, 10L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(bien);
        when(em.find(Candidature.class, 5L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(app);

        ApplicationOverrideService service = new ApplicationOverrideService();
        setField(service, "entityManager", em);
        setField(service, "managerAccess", access);
        setField(service, "publisher", publisher);

        ApplicationDto dto = service.force(5L, "Garant bancaire solide");
        assertEquals("FORCEE", dto.statut());
        verify(publisher).publish(eq("CandidatureForcee"), anyString(), eq(5L), any());
        assertThrows(IllegalArgumentException.class, () -> service.force(5L, "  "));
    }

    @Test
    @SuppressWarnings("unchecked")
    void leaseTerminationAndQueryServicesWork() throws Exception {
        EntityManager em = mock(EntityManager.class);
        ManagerAccess access = mock(ManagerAccess.class);
        BusinessEventPublisher publisher = mock(BusinessEventPublisher.class);

        Appartement bien = new Appartement();
        setId(bien, 10L);
        bien.setReference("APP-10");
        bien.setStatut("LOUE");

        Candidat loc = new Candidat();
        setId(loc, 88L);
        loc.setNom("El Amrani");
        loc.setPrenom("Karim");

        Bail bail = new Bail();
        setId(bail, 42L);
        bail.setReference("BAIL-42");
        bail.setBien(bien);
        bail.setLocataire(loc);
        bail.setStatut("ACTIF");
        setField(bail, "version", 1);
        bail.setDateDebut(LocalDate.now().minusMonths(6));
        bail.setDateFin(LocalDate.now().plusMonths(6));
        bail.setLoyerMensuel(new BigDecimal("4500.00"));
        bail.setChargesMensuelles(new BigDecimal("300.00"));
        bail.setDepotGarantie(new BigDecimal("4500.00"));

        TypedQuery<Long> q = mock(TypedQuery.class);
        when(em.createQuery(anyString(), eq(Long.class))).thenReturn(q);
        when(q.setParameter("id", 42L)).thenReturn(q);
        when(q.getResultList()).thenReturn(List.of(10L));
        when(em.find(Bien.class, 10L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(bien);
        when(em.find(Bail.class, 42L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(bail);
        when(em.find(Bail.class, 42L)).thenReturn(bail);

        LeaseQueryService queryService = new LeaseQueryService();
        setField(queryService, "entityManager", em);
        setField(queryService, "managerAccess", access);
        LeaseDetailsDto details = queryService.get(42L);
        assertEquals("BAIL-42", details.reference());
        assertThrows(EntityNotFoundException.class, () -> queryService.get(999L));

        LeaseTerminationService termService = new LeaseTerminationService();
        setField(termService, "entityManager", em);
        setField(termService, "managerAccess", access);
        setField(termService, "publisher", publisher);
        LeaseDto terminated = termService.terminate(42L, 1, LocalDate.now());
        assertEquals("RESILIE", terminated.statut());
        assertEquals("DISPONIBLE", bien.getStatut());
        verify(publisher).publish(eq("BailTermine"), anyString(), eq(42L), any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void dashboardIndicatorsAndLeaseRevisionWork() throws Exception {
        EntityManager em = mock(EntityManager.class);
        ManagerAccess access = mock(ManagerAccess.class);
        Utilisateur mgr = new Utilisateur();
        setId(mgr, 7L);
        when(access.current()).thenReturn(mgr);

        TypedQuery<Long> countQ = mock(TypedQuery.class);
        when(em.createQuery(anyString(), eq(Long.class))).thenReturn(countQ);
        when(countQ.setParameter(anyString(), any())).thenReturn(countQ);
        when(countQ.getSingleResult()).thenReturn(3L);

        DashboardIndicatorsService dash = new DashboardIndicatorsService();
        setField(dash, "entityManager", em);
        setField(dash, "managerAccess", access);
        var snap = dash.snapshot();
        assertEquals(3L, snap.availableProperties());
        assertEquals(3L, snap.activeLeases());

        Bail bail = new Bail();
        setId(bail, 42L);
        Appartement bien = new Appartement();
        setId(bien, 10L);
        bail.setBien(bien);
        bail.setStatut("ACTIF");
        setField(bail, "version", 1);
        bail.setDateDebut(LocalDate.of(2025, 1, 1));
        bail.setDateFin(LocalDate.of(2027, 1, 1));
        bail.setLoyerMensuel(new BigDecimal("4000.00"));
        bail.setIndiceRevision(new BigDecimal("5.00"));

        when(em.find(Bail.class, 42L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(bail);
        LeaseRevisionService revService = new LeaseRevisionService(em, access,
                java.time.Clock.fixed(java.time.Instant.parse("2026-06-01T10:00:00Z"), java.time.ZoneOffset.UTC));
        BusinessEventPublisher pub = mock(BusinessEventPublisher.class);
        setField(revService, "publisher", pub);

        var rev = revService.revise(42L, 1, LocalDate.of(2026, 2, 1), new BigDecimal("4200.00"));
        assertEquals(new BigDecimal("4200.00"), rev.newRent());
        assertThrows(IllegalStateException.class,
                () -> revService.revise(42L, 1, LocalDate.of(2026, 2, 1), new BigDecimal("5000.00")));
    }

    @Test
    @SuppressWarnings("unchecked")
    void visitReminderServicePublishesRemindersAndMarksSent() throws Exception {
        EntityManager em = mock(EntityManager.class);
        BusinessEventPublisher pub = mock(BusinessEventPublisher.class);

        Appartement bien = new Appartement();
        setId(bien, 10L);
        Candidat cand = new Candidat();
        setId(cand, 88L);
        cand.setEmail("cand@test.local");
        Utilisateur agent = new Utilisateur();
        setId(agent, 5L);

        LocalDate tomorrow = LocalDate.now().plusDays(1);
        com.immogest.core.entity.Visite visite = new com.immogest.core.entity.Visite();
        setId(visite, 33L);
        visite.setBien(bien);
        visite.setCandidat(cand);
        visite.setAgent(agent);
        visite.setStatut("PLANIFIEE");
        visite.setDateDebut(tomorrow.atTime(10, 0));
        visite.setRappelEnvoye(false);

        TypedQuery<Object[]> q = mock(TypedQuery.class);
        when(em.createQuery(anyString(), eq(Object[].class))).thenReturn(q);
        when(q.setParameter("id", 33L)).thenReturn(q);
        when(q.getResultList()).thenReturn(List.<Object[]>of(new Object[]{5L, 10L}));
        when(em.find(Utilisateur.class, 5L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(agent);
        when(em.find(Bien.class, 10L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(bien);
        when(em.find(com.immogest.core.entity.Visite.class, 33L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(visite);

        VisitReminderService reminderService = new VisitReminderService();
        setField(reminderService, "entityManager", em);
        setField(reminderService, "publisher", pub);
        assertTrue(reminderService.remind(33L, tomorrow));

        assertTrue(visite.getRappelEnvoye());
        verify(pub).publish(eq("VisiteRappelJ1"), anyString(), eq(33L), any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void leaseSigningServiceActivatesLeaseAndPublishesEvent() throws Exception {
        EntityManager em = mock(EntityManager.class);
        ManagerAccess access = mock(ManagerAccess.class);
        com.immogest.core.integration.LeaseIntegrationClient integrations =
                mock(com.immogest.core.integration.LeaseIntegrationClient.class);
        BusinessEventPublisher pub = mock(BusinessEventPublisher.class);
        TenantSignatureProofService proof = mock(TenantSignatureProofService.class);

        Utilisateur mgr = new Utilisateur();
        setId(mgr, 7L);
        mgr.setKeycloakId("user_mgr7");
        when(access.current()).thenReturn(mgr);

        Proprietaire owner = new Proprietaire();
        setId(owner, 15L);

        Appartement bien = new Appartement();
        setId(bien, 10L);
        bien.setStatut("RESERVE");
        bien.setProprietaire(owner);

        Candidat loc = new Candidat();
        setId(loc, 88L);
        loc.setBloqueImpayes(false);

        Candidature app = new Candidature();
        setId(app, 5L);
        app.setStatut("RETENUE");
        app.setCandidat(loc);
        app.setDateLimiteSignature(java.time.LocalDateTime.now().plusDays(2));

        Bail bail = new Bail();
        setId(bail, 42L);
        bail.setReference("BAIL-42");
        bail.setBien(bien);
        bail.setLocataire(loc);
        bail.setCandidature(app);
        bail.setStatut("EN_ATTENTE_SIGNATURE");
        setField(bail, "version", 1);
        bail.setDateDebut(LocalDate.of(2026, 1, 1));
        bail.setDateFin(LocalDate.of(2027, 1, 1));
        bail.setLoyerMensuel(new BigDecimal("4500.00"));
        bail.setChargesMensuelles(new BigDecimal("300.00"));
        bail.setDepotGarantie(new BigDecimal("4500.00"));

        TypedQuery<Long> q = mock(TypedQuery.class);
        when(em.createQuery(anyString(), eq(Long.class))).thenReturn(q);
        when(q.setParameter("id", 42L)).thenReturn(q);
        when(q.getResultList()).thenReturn(List.of(10L));
        when(em.find(Bien.class, 10L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(bien);
        when(em.find(Bail.class, 42L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(bail);

        String payloadB64 = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"user_mgr7\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        String jwt = "hdr." + payloadB64 + ".sig";

        LeaseSigningService signingService = new LeaseSigningService();
        setField(signingService, "entityManager", em);
        setField(signingService, "managerAccess", access);
        setField(signingService, "integrations", integrations);
        setField(signingService, "publisher", pub);
        setField(signingService, "signatureProof", proof);

        LeaseDto result = signingService.sign(42L, 1, jwt, "corr-sign-1");
        assertEquals("ACTIF", result.statut());
        assertEquals("LOUE", bien.getStatut());
        assertEquals("ACCEPTEE", app.getStatut());
        verify(integrations).requireEligible(10L, jwt, "corr-sign-1");
        verify(integrations).createRentSchedule(bail, jwt, "corr-sign-1");
        verify(pub).publish(eq("BailSigne"), anyString(), eq(42L), any());
    }

    private static void setId(Object entity, long id) throws Exception {
        Class<?> c = entity.getClass();
        while (c != null) {
            try {
                Field f = c.getDeclaredField("id");
                f.setAccessible(true);
                f.set(entity, id);
                return;
            } catch (NoSuchFieldException ignored) {
                c = c.getSuperclass();
            }
        }
        throw new NoSuchFieldException("id on " + entity.getClass());
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
