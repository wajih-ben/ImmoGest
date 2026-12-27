package com.immogest.ms.maintenanceservice.security;

import com.immogest.ms.maintenanceservice.dto.OrdreInterventionDto;
import java.util.Collection;
import org.springframework.data.domain.Page;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * S-07 : Controle de propriete ressource pour PROPRIETAIRE.
 */
public final class OwnershipGuard {

    private OwnershipGuard() {
    }

    public static void checkBienAccess(Authentication auth, Long bienId) {
        if (bienId == null || !hasRole(auth, "PROPRIETAIRE") || hasPrivilegedRole(auth)) {
            return;
        }
        Collection<Long> bienIds = extractLongListClaim(auth, "bienIds");
        if (bienIds != null && !bienIds.contains(bienId)) {
            throw new AccessDeniedException("S-07 : Bien hors portefeuille proprietaire");
        }
    }

    public static void checkOrdrePage(Authentication auth, Page<OrdreInterventionDto> page) {
        if (page == null || page.isEmpty() || !hasRole(auth, "PROPRIETAIRE") || hasPrivilegedRole(auth)) {
            return;
        }
        Collection<Long> bienIds = extractLongListClaim(auth, "bienIds");
        if (bienIds != null) {
            boolean anyForeign = page.getContent().stream()
                .anyMatch(o -> o.bienId() != null && !bienIds.contains(o.bienId()));
            if (anyForeign) {
                throw new AccessDeniedException("S-07 : Ordre d'intervention hors portefeuille proprietaire");
            }
        }
    }

    private static boolean hasPrivilegedRole(Authentication auth) {
        return hasRole(auth, "ADMIN") || hasRole(auth, "GESTIONNAIRE")
            || hasRole(auth, "TECHNICIEN") || hasRole(auth, "COMPTABLE");
    }

    private static boolean hasRole(Authentication auth, String role) {
        if (auth == null || auth.getAuthorities() == null) {
            return false;
        }
        String target = "ROLE_" + role;
        return auth.getAuthorities().stream().anyMatch(a -> target.equals(a.getAuthority()));
    }

    private static Collection<Long> extractLongListClaim(Authentication auth, String claimName) {
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            Object raw = jwt.getClaim(claimName);
            if (raw instanceof Collection<?> col) {
                return col.stream()
                    .filter(Number.class::isInstance)
                    .map(n -> ((Number) n).longValue())
                    .toList();
            }
        }
        return null;
    }
}
