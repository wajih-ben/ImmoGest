package com.immogest.core.rest;

import com.immogest.core.dto.BienSearchRequest;
import com.immogest.core.dto.BienSearchResultDto;
import com.immogest.core.dto.BienCreateRequest;
import com.immogest.core.dto.BienCreatedDto;
import com.immogest.core.dto.BienDetailsDto;
import com.immogest.core.dto.BienUpdateRequest;
import com.immogest.core.dto.VersionRequest;
import com.immogest.core.ejb.BienManagementService;
import com.immogest.core.ejb.BienSearchService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.EJB;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import java.math.BigDecimal;

@Path("/biens")
@Produces(MediaType.APPLICATION_JSON)
@Tag(name = "Biens")
public class BienResource {
    @EJB
    private BienSearchService searchService;

    @EJB
    private BienManagementService management;

    public BienResource() {
    }

    BienResource(BienSearchService searchService) {
        this.searchService = searchService;
    }

    @GET
    @Operation(summary = "Search available properties with paged filters")
    @APIResponse(responseCode = "200", description = "Paged property summaries")
    @APIResponse(responseCode = "400", description = "Invalid search filters")
    public BienSearchResultDto search(
            @QueryParam("ville") String ville,
            @QueryParam("quartier") String quartier,
            @QueryParam("type") String typeCode,
            @QueryParam("surfaceMin") String surfaceMin,
            @QueryParam("surfaceMax") String surfaceMax,
            @QueryParam("loyerMin") String loyerMin,
            @QueryParam("loyerMax") String loyerMax,
            @QueryParam("page") String page,
            @QueryParam("pageSize") String pageSize
    ) {
        try {
            BienSearchRequest request = new BienSearchRequest(
                    ville, quartier, typeCode,
                    decimal(surfaceMin), decimal(surfaceMax),
                    decimal(loyerMin), decimal(loyerMax),
                    integer(page, 0), integer(pageSize, 20)
            );
            return searchService.searchAvailable(request);
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException("Invalid property search filters", exception);
        }
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @RolesAllowed("GESTIONNAIRE")
    @Operation(summary = "Create a property in the manager's portfolio")
    @APIResponse(responseCode = "200", description = "Created property ID")
    public BienCreatedDto create(BienCreateRequest request) {
        return new BienCreatedDto(management.create(request));
    }

    @GET
    @Path("/{id}")
    @RolesAllowed("GESTIONNAIRE")
    @Operation(summary = "Read a property and its current version")
    @APIResponse(responseCode = "200", description = "Manager property details")
    public BienDetailsDto get(@PathParam("id") long id) {
        return management.get(id);
    }

    @PUT
    @Path("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    @RolesAllowed("GESTIONNAIRE")
    @Operation(summary = "Update an available property")
    @APIResponse(responseCode = "204", description = "Property updated")
    public Response update(@PathParam("id") long id, BienUpdateRequest request) {
        management.update(id, request);
        return Response.noContent().build();
    }

    @POST
    @Path("/{id}/archivage")
    @Consumes(MediaType.APPLICATION_JSON)
    @RolesAllowed("GESTIONNAIRE")
    @Operation(summary = "Archive an available property")
    @APIResponse(responseCode = "204", description = "Property archived")
    public Response archive(@PathParam("id") long id, VersionRequest request) {
        if (request == null || request.expectedVersion() == null || request.expectedVersion() < 0) {
            throw new IllegalArgumentException("Expected property version is required");
        }
        management.archive(id, request.expectedVersion());
        return Response.noContent().build();
    }

    private BigDecimal decimal(String value) {
        return value == null || value.isBlank() ? null : new BigDecimal(value.trim());
    }

    private int integer(String value, int defaultValue) {
        return value == null || value.isBlank() ? defaultValue : Integer.parseInt(value.trim());
    }
}
