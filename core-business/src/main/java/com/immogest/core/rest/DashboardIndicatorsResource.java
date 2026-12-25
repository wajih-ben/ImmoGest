package com.immogest.core.rest;

import com.immogest.core.dto.DashboardIndicatorsDto;
import com.immogest.core.ejb.DashboardIndicatorsService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.EJB;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

/** Manager-scoped counts for the E2 dashboard. */
@Path("/indicateurs")
@Produces(MediaType.APPLICATION_JSON)
@RolesAllowed("GESTIONNAIRE")
@Tag(name = "Tableau de bord")
public class DashboardIndicatorsResource {
    @EJB
    private DashboardIndicatorsService indicators;

    @GET
    @Operation(summary = "Read the current manager's dashboard counts")
    @APIResponse(responseCode = "200", description = "Counts within the direct portfolio")
    @APIResponse(responseCode = "403", description = "Manager access required")
    public DashboardIndicatorsDto get() {
        return indicators.snapshot();
    }
}
