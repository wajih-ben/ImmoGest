package com.immogest.core.rest;

import com.immogest.core.dto.OwnerMandateCreateRequest;
import com.immogest.core.dto.OwnerMandateDetailsDto;
import com.immogest.core.ejb.OwnerMandateService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.EJB;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

/** Owner and mandate management for an exclusive direct portfolio. */
@Path("/proprietaires/{ownerId}/mandats/{mandateId}")
@Produces(MediaType.APPLICATION_JSON)
@RolesAllowed("GESTIONNAIRE")
@Tag(name = "Propriétaires et mandats")
public class OwnerMandateResource {
    @EJB
    private OwnerMandateService owners;

    @GET
    @Operation(summary = "Read an owner and mandate in the manager's exclusive portfolio")
    @APIResponse(responseCode = "200", description = "Owner and mandate details")
    @APIResponse(responseCode = "403", description = "Owner has no property or is shared")
    public OwnerMandateDetailsDto get(@PathParam("ownerId") long ownerId,
                                      @PathParam("mandateId") long mandateId) {
        return owners.get(ownerId, mandateId);
    }

    @PUT
    @Consumes(MediaType.APPLICATION_JSON)
    @Operation(summary = "Replace owner contact and mandate terms")
    @APIResponse(responseCode = "200", description = "Updated owner and mandate details")
    @APIResponse(responseCode = "403", description = "Owner has no property or is shared")
    public OwnerMandateDetailsDto update(@PathParam("ownerId") long ownerId,
                                         @PathParam("mandateId") long mandateId,
                                         OwnerMandateCreateRequest request) {
        return owners.update(ownerId, mandateId, request);
    }
}
