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
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;

import java.util.Objects;
import java.util.Optional;

/** Public listing for F-05; management views need separate portfolio checks. */
@Stateless
public class BienSearchService {
    @EJB
    private BienRepository repository;

    @EJB
    private ManagerAccess managerAccess;

    public BienSearchService() {
    }

    BienSearchService(BienRepository repository) {
        this.repository = repository;
    }

    BienSearchService(BienRepository repository, ManagerAccess managerAccess) {
        this.repository = repository;
        this.managerAccess = managerAccess;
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

    @PermitAll
    public Optional<BienSummaryDto> findAvailable(long id) {
        if (id <= 0) return Optional.empty();
        return repository.findById(id)
                .filter(bien -> "DISPONIBLE".equals(bien.getStatut()))
                .map(this::toSummary);
    }

    @RolesAllowed("GESTIONNAIRE")
    public boolean canManage(long id) {
        if (id <= 0) return false;
        return repository.findById(id)
                .filter(bien -> bien.getGestionnaire() != null)
                .map(bien -> managerAccess.accessibleManagerIds().contains(bien.getGestionnaire().getId()))
                .orElse(false);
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
