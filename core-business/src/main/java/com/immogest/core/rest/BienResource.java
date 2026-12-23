package com.immogest.core.rest;

import com.immogest.core.dto.BienSearchRequest;
import com.immogest.core.dto.BienSearchResultDto;
import com.immogest.core.ejb.BienSearchService;
import jakarta.ejb.EJB;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

import java.math.BigDecimal;

@Path("/biens")
@Produces(MediaType.APPLICATION_JSON)
public class BienResource {
    @EJB
    private BienSearchService searchService;

    public BienResource() {
    }

    BienResource(BienSearchService searchService) {
        this.searchService = searchService;
    }

    @GET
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

    private BigDecimal decimal(String value) {
        return value == null || value.isBlank() ? null : new BigDecimal(value.trim());
    }

    private int integer(String value, int defaultValue) {
        return value == null || value.isBlank() ? defaultValue : Integer.parseInt(value.trim());
    }
}
