package com.immogest.ms.incidentservice.security;

import com.immogest.ms.incidentservice.dto.IncidentDto;
import java.util.Collection;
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

    public static void checkDeclareLocataire(Authentication auth, Long requestLocataireId) {
        if (!hasRole(auth, "LOCATAIRE") || hasPrivilegedRole(auth)) {
            return;
        }
        Long callerId = extractLongClaim(auth, "locataireId");
        if (callerId != null && !Objects.equals(callerId, requestLocataireId)) {
            throw new AccessDeniedException("S-07 : Un locataire ne peut declarer un incident que pour lui-meme");
        }
    }

    public static void checkIncidentAccess(Authentication auth, IncidentDto incident) {
        if (incident == null || hasPrivilegedRole(auth)) {
            return;
        }
        if (hasRole(auth, "LOCATAIRE")) {
            Long callerLocataireId = extractLongClaim(auth, "locataireId");
            if (callerLocataireId != null && !Objects.equals(callerLocataireId, incident.locataireId())) {
                throw new AccessDeniedException("S-07 : Incident hors locataire connecte");
            }
        }
        if (hasRole(auth, "PROPRIETAIRE")) {
            Collection<Long> bienIds = extractLongListClaim(auth, "bienIds");
            if (bienIds != null && !bienIds.contains(incident.bienId())) {
                throw new AccessDeniedException("S-07 : Incident hors biens du proprietaire");
            }
        }
    }

    public static void checkIncidentPage(Authentication auth, Page<IncidentDto> page) {
        if (page == null || page.isEmpty() || hasPrivilegedRole(auth)) {
            return;
        }
        for (IncidentDto dto : page.getContent()) {
            checkIncidentAccess(auth, dto);
        }
    }

    private static boolean hasPrivilegedRole(Authentication auth) {
        return hasRole(auth, "ADMIN") || hasRole(auth, "GESTIONNAIRE") || hasRole(auth, "TECHNICIEN");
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
