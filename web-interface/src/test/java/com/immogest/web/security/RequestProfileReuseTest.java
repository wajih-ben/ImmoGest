package com.immogest.web.security;

import jakarta.persistence.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RequestProfileReuseTest {
    @Test void requestSnapshotAvoidsSecondReadButNextRequestChecksDeactivation() {
        EntityManager em = mock(EntityManager.class);
        Query query = mock(Query.class, RETURNS_SELF);
        when(em.createNativeQuery(anyString())).thenReturn(query);
        when(query.getResultList()).thenReturn(
                List.<Object[]>of(new Object[]{true, "Amine", "Nahli", "user@example.test"}),
                List.<Object[]>of(new Object[]{false, "Amine", "Nahli", "user@example.test"}));
        var profiles = new LocalUserProfileService(em, mock(ClerkProfileClient.class));
        var user = new CurrentUserView(true, "user_test", Role.ADMIN, null, null);
        var snapshot = profiles.lookupAccount(user.subject());
        assertFalse(snapshot.deactivated());
        assertEquals("Amine Nahli", profiles.ensureProfile(user, snapshot).displayName());
        verify(query, times(1)).getResultList();
        var nextRequest = profiles.lookupAccount(user.subject());
        assertTrue(nextRequest.deactivated());
        assertThrows(SecurityException.class, () -> profiles.ensureProfile(user, nextRequest));
    }
}
