package com.immogest.core.ejb;

import com.immogest.core.dto.BienSearchRequest;
import com.immogest.core.dto.BienSearchResultDto;
import com.immogest.core.dto.BienSummaryDto;
import com.immogest.core.entity.Adresse;
import com.immogest.core.entity.Bien;
import com.immogest.core.entity.TypeBien;
import com.immogest.core.repository.BienPage;
import com.immogest.core.repository.BienRepository;
import com.immogest.core.repository.BienSearchFilter;
import jakarta.annotation.security.PermitAll;
import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;

import java.util.Objects;

/** Public listing for F-05; management views need separate portfolio checks. */
@Stateless
public class BienSearchService {
    @EJB
    private BienRepository repository;

    public BienSearchService() {
    }

    BienSearchService(BienRepository repository) {
        this.repository = repository;
    }

    @PermitAll
    public BienSearchResultDto searchAvailable(BienSearchRequest request) {
        Objects.requireNonNull(request, "request");
        BienSearchFilter filter = new BienSearchFilter(
                request.ville(), request.quartier(), request.typeCode(),
                request.surfaceMin(), request.surfaceMax(),
                request.loyerMin(), request.loyerMax(),
                "DISPONIBLE", request.page(), request.pageSize()
        );
        BienPage page = repository.search(filter);
        return new BienSearchResultDto(
                page.items().stream().map(this::toSummary).toList(),
                page.total(), page.page(), page.pageSize()
        );
    }

    private BienSummaryDto toSummary(Bien bien) {
        Adresse adresse = bien.getAdresse();
        TypeBien type = bien.getTypeBien();
        return new BienSummaryDto(
                bien.getId(), bien.getReference(), type == null ? null : type.getCode(),
                adresse.getVille(), adresse.getQuartier(), bien.getSurface(),
                bien.getNbPieces(), bien.getLoyerBase(), bien.getCharges()
        );
    }
}
