package com.immogest.core.rest;

import com.immogest.core.dto.PropertyHistoryEntryDto;
import com.immogest.core.ejb.PropertyHistoryService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.EJB;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.NotAuthorizedException;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import java.util.List;

/** F-03 history aggregated from the core and E3 services. */
@Path("/biens/{bienId}/historique")
@Produces(MediaType.APPLICATION_JSON)
@RolesAllowed("GESTIONNAIRE")
@Tag(name = "Biens")
public class PropertyHistoryResource {
    @EJB
    private PropertyHistoryService history;

    @GET
    @Operation(summary = "Read the recent history of a managed property")
    @APIResponse(responseCode = "200", description = "Recent dated entries from core and E3")
    @APIResponse(responseCode = "401", description = "Missing or malformed bearer token")
    @APIResponse(responseCode = "403", description = "Property outside the manager's portfolio")
    @APIResponse(responseCode = "503", description = "An E3 history service is unavailable")
    public List<PropertyHistoryEntryDto> recent(
            @PathParam("bienId") long bienId,
            @QueryParam("limit") @DefaultValue("20") int limit,
            @HeaderParam("Authorization") String authorization,
            @HeaderParam("X-Correlation-Id") String correlationId) {
        return history.recentHistory(bienId, limit, bearerToken(authorization), correlationId);
    }

    private String bearerToken(String authorization) {
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new NotAuthorizedException("Bearer");
        }
        String token = authorization.substring(7).trim();
        if (token.isEmpty() || token.length() > 8192 || !token.matches("[A-Za-z0-9._-]+")) {
            throw new NotAuthorizedException("Bearer");
        }
        return token;
    }
}
