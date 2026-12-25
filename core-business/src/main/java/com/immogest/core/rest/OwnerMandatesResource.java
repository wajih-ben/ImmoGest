package com.immogest.core.rest;

import com.immogest.core.dto.MandateTermsRequest;
import com.immogest.core.dto.OwnerMandateDetailsDto;
import com.immogest.core.ejb.OwnerMandateService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.EJB;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import java.util.List;

/** Mandates of an owner in one manager's direct portfolio. */
@Path("/proprietaires/{ownerId}/mandats")
@Produces(MediaType.APPLICATION_JSON)
@RolesAllowed("GESTIONNAIRE")
@Tag(name = "Propriétaires et mandats")
public class OwnerMandatesResource {
    @EJB
    private OwnerMandateService owners;

    @GET
    @Operation(summary = "List mandates for an owner in the manager's exclusive portfolio")
    @APIResponse(responseCode = "200", description = "Mandates")
    @APIResponse(responseCode = "403", description = "Owner has no property or is shared")
    public List<OwnerMandateDetailsDto> list(@PathParam("ownerId") long ownerId) {
        return owners.list(ownerId);
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Operation(summary = "Create another mandate for an owner")
    @APIResponse(responseCode = "200", description = "Created mandate")
    @APIResponse(responseCode = "403", description = "Owner has no property or is shared")
    public OwnerMandateDetailsDto create(@PathParam("ownerId") long ownerId,
                                         MandateTermsRequest request) {
        return owners.createMandate(ownerId, request);
    }
}
