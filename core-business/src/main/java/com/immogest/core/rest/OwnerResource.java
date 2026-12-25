package com.immogest.core.rest;

import com.immogest.core.dto.OwnerPortfolioCreateRequest;
import com.immogest.core.dto.OwnerPortfolioCreatedDto;
import com.immogest.core.dto.OwnerPageDto;
import com.immogest.core.ejb.OwnerMandateService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.EJB;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

/** Creates an owner, first mandate and first property atomically. */
@Path("/proprietaires")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed("GESTIONNAIRE")
@Tag(name = "Propriétaires et mandats")
public class OwnerResource {
    @EJB
    private OwnerMandateService owners;

    @GET
    @Operation(summary = "List owners in the manager's exclusive direct portfolio")
    @APIResponse(responseCode = "200", description = "Paged owner summaries")
    public OwnerPageDto list(@QueryParam("page") Integer page,
                             @QueryParam("pageSize") Integer pageSize) {
        return owners.listOwners(page == null ? 0 : page, pageSize == null ? 20 : pageSize);
    }

    @POST
    @Operation(summary = "Create an owner, first mandate and first property")
    @APIResponse(responseCode = "200", description = "Created owner, mandate and property IDs")
    public OwnerPortfolioCreatedDto create(OwnerPortfolioCreateRequest request) {
        return owners.createOwnerWithFirstProperty(request);
    }
}
