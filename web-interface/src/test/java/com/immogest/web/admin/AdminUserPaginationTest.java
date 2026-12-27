package com.immogest.web.admin;

import com.immogest.web.security.Role;
import jakarta.persistence.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminUserPaginationTest {
    @Test void sqlPaginationBoundsRowsAndKeepsSearchParameterized() {
        EntityManager em = mock(EntityManager.class);
        Query count = mock(Query.class, RETURNS_SELF);
        Query page = mock(Query.class, RETURNS_SELF);
        when(em.createNativeQuery(startsWith("SELECT COUNT(*)"))).thenReturn(count);
        when(em.createNativeQuery(contains("LEFT JOIN agence"))).thenReturn(page);
        when(count.getSingleResult()).thenReturn(25L);
        when(page.getResultList()).thenReturn(List.<Object[]>of(new Object[]{
                3L, "user_test", "test", "user@example.test", "Nom", "Prenom", null, "LOCATAIRE", true, null, null, null}));
        var service = new AdminConsoleService(em, mock(ClerkAdminClient.class));
        var result = service.searchUsers("user_admin", Role.ADMIN, "O'Reilly_%", "LOCATAIRE", Integer.MAX_VALUE);
        assertEquals(25L, result.total());
        assertEquals(2, result.page());
        assertEquals(1, result.items().size());
        verify(page).setFirstResult(20);
        verify(page).setMaxResults(10);
        verify(page).setParameter("search", "o'reilly_%");
        verify(count).setParameter("role", "LOCATAIRE");
        assertThrows(SecurityException.class, () -> service.searchUsers("user_x", Role.LOCATAIRE, "", "", 0));
    }

    @Test void emptySearchAvoidsFetchingRowsAndInvalidRoleFailsBeforeSql() {
        EntityManager em = mock(EntityManager.class);
        Query count = mock(Query.class, RETURNS_SELF);
        when(em.createNativeQuery(anyString())).thenReturn(count);
        when(count.getSingleResult()).thenReturn(0L);
        var service = new AdminConsoleService(em, mock(ClerkAdminClient.class));
        var result = service.searchUsers("user_admin", Role.ADMIN, "nothing", "", -5);
        assertEquals(0, result.page());
        assertTrue(result.items().isEmpty());
        verify(count, never()).getResultList();
        assertThrows(IllegalArgumentException.class, () -> service.searchUsers("user_admin", Role.ADMIN, "", "UNKNOWN", 0));
    }
}
