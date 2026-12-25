package com.immogest.core.rest;

import com.immogest.core.dto.LeaseDetailsDto;
import com.immogest.core.ejb.LeaseQueryService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.EJB;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

/** Manager-facing lease read endpoint. */
@Path("/baux")
@Produces(MediaType.APPLICATION_JSON)
@RolesAllowed("GESTIONNAIRE")
@Tag(name = "Baux")
public class LeaseResource {
    @EJB
    private LeaseQueryService leases;

    @GET
    @Path("/{id}")
    @Operation(summary = "Read a lease and its current version")
    @APIResponse(responseCode = "200", description = "Lease details for the manager's portfolio")
    @APIResponse(responseCode = "403", description = "Lease outside the manager's portfolio")
    @APIResponse(responseCode = "404", description = "Lease not found")
    public LeaseDetailsDto get(@PathParam("id") long id) {
        return leases.get(id);
    }
}
