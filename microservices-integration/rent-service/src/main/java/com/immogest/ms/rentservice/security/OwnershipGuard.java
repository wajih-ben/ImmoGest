package com.immogest.ms.rentservice.security;

import com.immogest.ms.rentservice.dto.AppelLoyerDto;
import java.util.Objects;
import org.springframework.data.domain.Page;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * S-07 : Controle de propriete ressource pour LOCATAIRE et PROPRIETAIRE.
 */
public final class OwnershipGuard {

    private OwnershipGuard() {
    }

    public static void checkProprietaireId(Authentication auth, Long proprietaireId) {
        if (!hasRole(auth, "PROPRIETAIRE") || hasPrivilegedRole(auth)) {
            return;
        }
        Long callerId = extractLongClaim(auth, "proprietaireId");
        if (callerId != null && !Objects.equals(callerId, proprietaireId)) {
            throw new AccessDeniedException("S-07 : Ressource proprietaire hors portefeuille");
        }
    }

    public static void checkAppelPage(Authentication auth, Page<AppelLoyerDto> page) {
        if (auth == null || hasPrivilegedRole(auth) || page == null || page.isEmpty()) {
            return;
        }
        if (hasRole(auth, "LOCATAIRE")) {
            Long callerLocataireId = extractLongClaim(auth, "locataireId");
            if (callerLocataireId != null) {
                boolean anyForeign = page.getContent().stream()
                    .anyMatch(a -> a.locataireId() != null && !Objects.equals(a.locataireId(), callerLocataireId));
                if (anyForeign) {
                    throw new AccessDeniedException("S-07 : Appel de loyer hors locataire connecte");
                }
            }
        }
    }

    private static boolean hasPrivilegedRole(Authentication auth) {
        return hasRole(auth, "ADMIN") || hasRole(auth, "GESTIONNAIRE") || hasRole(auth, "COMPTABLE");
    }

    private static boolean hasRole(Authentication auth, String role) {
        if (auth == null || auth.getAuthorities() == null) {
            return false;
        }
        String target = "ROLE_" + role;
        return auth.getAuthorities().stream().anyMatch(a -> target.equals(a.getAuthority()));
    }

    private static Long extractLongClaim(Authentication auth, String claimName) {
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            Object raw = jwt.getClaim(claimName);
            if (raw instanceof Number num) {
                return num.longValue();
            }
            if (raw instanceof String str && !str.isBlank()) {
                try {
                    return Long.parseLong(str.trim());
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
        }
        return null;
    }
}
