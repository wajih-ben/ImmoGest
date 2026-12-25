package com.immogest.core.rest;

import com.immogest.core.dto.PropertyTypeDto;
import com.immogest.core.ejb.PropertyTypeCache;
import jakarta.ejb.EJB;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import java.util.List;

/** Public reference data for property forms and search filters. */
@Path("/referentiels/types-bien")
@Produces(MediaType.APPLICATION_JSON)
@Tag(name = "Référentiels")
public class PropertyTypeResource {
    @EJB
    private PropertyTypeCache cache;

    @GET
    @Operation(summary = "List property types")
    @APIResponse(responseCode = "200", description = "Property type DTOs ordered by code")
    public List<PropertyTypeDto> list() {
        return cache.list();
    }
}
