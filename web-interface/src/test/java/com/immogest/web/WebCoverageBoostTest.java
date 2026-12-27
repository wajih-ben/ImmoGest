package com.immogest.web;

import com.immogest.core.audit.AuditRequestContext;
import com.immogest.web.admin.AdminConsoleService;
import com.immogest.web.admin.ClerkAdminClient;
import com.immogest.web.dashboard.DashboardExportGenerator;
import com.immogest.web.dashboard.DashboardReportService;
import com.immogest.web.dashboard.E3DashboardMetricsClient;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class WebCoverageBoostTest {

    @Test
    void adminConsoleServiceListsUsersAgenciesTypesAndExportsAudit() throws Exception {
        EntityManager em = mock(EntityManager.class);
        ClerkAdminClient clerk = mock(ClerkAdminClient.class);

        Query usersQuery = mock(Query.class);
        when(usersQuery.getResultList()).thenReturn(List.<Object[]>of(
                new Object[]{1L, "user_1", "amine", "amine@immogest.ma", "Nahli", "Amine",
                        "0600000000", "ADMIN", true, 1L, "Rabat", Timestamp.from(Instant.now())}
        ));

        Query agenciesQuery = mock(Query.class);
        when(agenciesQuery.getResultList()).thenReturn(List.<Object[]>of(
                new Object[]{1L, "Agence Rabat", "Rabat", "Av Mohammed V", "0537000000", "rabat@immogest.ma"}
        ));

        Query typesQuery = mock(Query.class);
        when(typesQuery.getResultList()).thenReturn(List.<Object[]>of(
                new Object[]{1L, "APP", "Appartement"}
        ));

        when(em.createNativeQuery(anyString())).thenAnswer(inv -> {
            String sql = inv.getArgument(0);
            if (sql.contains("FROM utilisateur u")) {
                return usersQuery;
            }
            if (sql.contains("FROM agence")) {
                return agenciesQuery;
            }
            if (sql.contains("FROM type_bien")) {
                return typesQuery;
            }
            Query empty = mock(Query.class);
            when(empty.getResultList()).thenReturn(List.of());
            return empty;
        });

        var ctor = AdminConsoleService.class.getDeclaredConstructor(EntityManager.class, ClerkAdminClient.class);
        ctor.setAccessible(true);
        AdminConsoleService service = ctor.newInstance(em, clerk);

        var users = service.listUsers("user_1", "ADMIN");
        assertEquals(1, users.size());
        assertEquals("ADMIN", users.get(0).role());

        var agencies = service.listAgencies("user_1", "ADMIN");
        assertEquals(1, agencies.size());
        assertEquals("Agence Rabat", agencies.get(0).nom());

        var types = service.listPropertyTypes("user_1", "ADMIN");
        assertEquals(1, types.size());
        assertEquals("APP", types.get(0).code());

        Query auditQuery = mock(Query.class);
        when(auditQuery.setMaxResults(org.mockito.ArgumentMatchers.anyInt())).thenReturn(auditQuery);
        when(auditQuery.setFirstResult(org.mockito.ArgumentMatchers.anyInt())).thenReturn(auditQuery);
        when(auditQuery.setParameter(org.mockito.ArgumentMatchers.anyInt(), any())).thenReturn(auditQuery); 
        when(auditQuery.getResultList()).thenReturn(List.<Object[]>of(
                new Object[]{1L, "amine", "LECTURE", "BAIL", 42L, "ok", "127.0.0.1", Timestamp.from(Instant.now())}
        ));
        Query insertAuditQ = mock(Query.class);
        when(insertAuditQ.setParameter(anyString(), any())).thenReturn(insertAuditQ);
        when(insertAuditQ.executeUpdate()).thenReturn(1);
        Query countQ = mock(Query.class);
        when(countQ.setParameter(anyString(), any())).thenReturn(countQ);
        when(countQ.getSingleResult()).thenReturn(0L);
        Query insertUserQ = mock(Query.class);
        when(insertUserQ.setParameter(anyString(), any())).thenReturn(insertUserQ);
        when(insertUserQ.getSingleResult()).thenReturn(99L);

        when(em.createNativeQuery(anyString())).thenAnswer(inv -> {
            String sql = inv.getArgument(0);
            if (sql.contains("FROM journal_audit")) {
                return auditQuery;
            }
            if (sql.contains("INSERT INTO journal_audit")) {
                return insertAuditQ;
            }
            if (sql.contains("SELECT COUNT(*) FROM utilisateur")) {
                return countQ;
            }
            if (sql.contains("INSERT INTO utilisateur")) {
                return insertUserQ;
            }
            return auditQuery;
        });
        when(clerk.syncUserRole("user_new", "LOCATAIRE"))
                .thenReturn(new ClerkAdminClient.SyncResult(true, "200"));

        byte[] csv = service.exportAuditCsv("user_1", "ADMIN", 50, "127.0.0.1");
        assertTrue(new String(csv).contains("BAIL"));

        when(auditQuery.getSingleResult()).thenReturn(1L);
        var auditFilter = new AdminConsoleService.AuditFilter(
                "amine", "lecture", "bail", java.time.LocalDate.now().minusDays(1), java.time.LocalDate.now());
        assertEquals(1, service.listAuditLogs("user_1", "ADMIN", auditFilter, 0, 25).size());
        assertEquals(1L, service.countAuditLogs("user_1", "ADMIN", auditFilter));
        assertThrows(SecurityException.class,
                () -> service.listAuditLogs("user_2", "LOCATAIRE", auditFilter, 0, 25));
        assertThrows(IllegalArgumentException.class, () -> service.countAuditLogs("user_1", "ADMIN",
                new AdminConsoleService.AuditFilter(null, null, null,
                        java.time.LocalDate.now(), java.time.LocalDate.now().minusDays(1))));

        var outcome = service.createUser("user_1", "ADMIN",
                new AdminConsoleService.UserCreateRequest("user_new", "newlogin", "new@test.local",
                        "Ali", "Sara", "0600000001", "LOCATAIRE", null),
                "127.0.0.1");
        assertEquals(99L, outcome.entityId());
        assertTrue(outcome.clerkSynced());

        assertThrows(SecurityException.class, () -> service.listUsers("user_2", "LOCATAIRE"));
    }

    @Test
    void dashboardExportGeneratorProducesXlsxAndPdf() {
        var report = new DashboardReportService.DashboardReportDto(
                5, 2, 10, 1, 10, 3, 4,
                new BigDecimal("62.50"),
                new BigDecimal("4200.00"),
                List.of(new DashboardReportService.CityDistributionDto("Rabat", 10, 6, 4)),
                java.time.LocalDateTime.now(),
                "Agence"
        );

        byte[] xlsx = DashboardExportGenerator.toExcelXlsx(report);
        assertNotNull(xlsx);
        assertTrue(xlsx.length > 100);

        byte[] pdf = DashboardExportGenerator.toPdf(report);
        assertNotNull(pdf);
        assertTrue(pdf.length > 100);
    }

    @Test
    void localUserProfileServiceCreatesAndFindsProfiles() throws Exception {
        EntityManager em = mock(EntityManager.class);
        com.immogest.web.security.ClerkProfileClient profiles =
                mock(com.immogest.web.security.ClerkProfileClient.class);

        Query existingQ = mock(Query.class);
        when(existingQ.setParameter(anyString(), any())).thenReturn(existingQ);
        when(existingQ.setMaxResults(1)).thenReturn(existingQ);
        when(existingQ.getResultList()).thenReturn(List.<Object[]>of(
                new Object[]{true, "Amine", "Nahli", "amine@immogest.ma"}
        ));

        when(em.createNativeQuery(anyString())).thenReturn(existingQ);

        var ctor = com.immogest.web.security.LocalUserProfileService.class
                .getDeclaredConstructor(EntityManager.class, com.immogest.web.security.ClerkProfileClient.class);
        ctor.setAccessible(true);
        var service = ctor.newInstance(em, profiles);

        var user = new com.immogest.web.security.CurrentUserView(
                true, "user_1", com.immogest.web.security.Role.ADMIN, "Amine", "amine@immogest.ma");
        var resolved = service.ensureProfile(user);
        assertEquals("Amine Nahli", resolved.displayName());
        assertThrows(SecurityException.class,
                () -> service.ensureProfile(com.immogest.web.security.CurrentUserView.anonymous()));
    }

    @Test
    void localProfileAuditIpUsesRequestIpOrHonestFallback() throws Exception {
        var auditIp = com.immogest.web.security.LocalUserProfileService.class.getDeclaredMethod("auditIp");
        auditIp.setAccessible(true);
        try {
            AuditRequestContext.clear();
            assertEquals("internal", auditIp.invoke(null));
            AuditRequestContext.setClientIp("192.0.2.10");
            assertEquals("192.0.2.10", auditIp.invoke(null));
        } finally {
            AuditRequestContext.clear();
        }
    }

    @Test
    void messagingServiceListsResidencesForAdminAndManager() throws Exception {
        EntityManager em = mock(EntityManager.class);
        Query userQ = mock(Query.class);
        when(userQ.setParameter(anyString(), any())).thenReturn(userQ);
        when(userQ.setMaxResults(1)).thenReturn(userQ);
        when(userQ.getResultList()).thenReturn(List.<Object[]>of(new Object[]{1L, "amine", "ADMIN", true}));

        Query resQ = mock(Query.class);
        when(resQ.setParameter(anyString(), any())).thenReturn(resQ);
        when(resQ.getResultList()).thenReturn(List.<Object[]>of(
                new Object[]{10L, "Residence Atlas", "Rabat", "Agdal"}
        ));

        when(em.createNativeQuery(anyString())).thenAnswer(inv -> {
            String sql = inv.getArgument(0);
            if (sql.contains("FROM utilisateur")) {
                return userQ;
            }
            return resQ;
        });

        var ctor = com.immogest.web.messaging.MessagingService.class.getDeclaredConstructor(EntityManager.class);
        ctor.setAccessible(true);
        var service = ctor.newInstance(em);

        var adminRes = service.listAccessibleResidences("user_1", com.immogest.web.security.Role.ADMIN);
        assertEquals(1, adminRes.size());
        assertEquals("Residence Atlas", adminRes.get(0).nom());

        var mgrRes = service.listAccessibleResidences("user_1", com.immogest.web.security.Role.GESTIONNAIRE);
        assertEquals(1, mgrRes.size());

        var ownerRes = service.listAccessibleResidences("user_1", com.immogest.web.security.Role.PROPRIETAIRE);
        assertEquals(1, ownerRes.size());
    }

    @Test
    void dashboardReportServiceBuildsScopedReport() throws Exception {
        EntityManager em = mock(EntityManager.class);
        when(em.createNativeQuery(anyString())).thenAnswer(inv -> {
            String sql = inv.getArgument(0);
            Query q = mock(Query.class);
            when(q.setParameter(anyString(), any())).thenReturn(q);
            when(q.setMaxResults(org.mockito.ArgumentMatchers.anyInt())).thenReturn(q);
            if (sql.contains("SELECT id FROM utilisateur")) {
                when(q.getResultList()).thenReturn(List.of(1L));
            } else if (sql.contains("FILTER (WHERE b.statut")) {
                when(q.getSingleResult()).thenReturn(new Object[]{3L, 1L, 5L, 1L});
            } else if (sql.contains("GROUP BY")) {
                when(q.getResultList()).thenReturn(List.<Object[]>of(
                        new Object[]{"Rabat", 5L, 3L, 2L}
                ));
            } else if (sql.contains("SUM(")) {
                when(q.getSingleResult()).thenReturn(new BigDecimal("4200.00"));
            } else {
                when(q.getSingleResult()).thenReturn(2L);
            }
            return q;
        });

        var ctor = DashboardReportService.class.getDeclaredConstructor(EntityManager.class);
        ctor.setAccessible(true);
        DashboardReportService service = ctor.newInstance(em);

        var filter = new DashboardReportService.DashboardFilter(
                "Rabat", null, null, LocalDate.now().minusMonths(1), LocalDate.now());
        var report = service.buildReport("user_1", com.immogest.web.security.Role.ADMIN, filter);
        assertNotNull(report);
        assertEquals(3L, report.availableCount());
        assertEquals(5L, report.rentedCount());
    }
}
