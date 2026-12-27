package com.immogest.ms.rentservice.controller;

import com.immogest.ms.rentservice.dto.AppelLoyerDto;
import com.immogest.ms.rentservice.dto.AppelLoyerRequest;
import com.immogest.ms.rentservice.dto.CreateScheduleRequest;
import com.immogest.ms.rentservice.dto.DossierImpayeDto;
import com.immogest.ms.rentservice.dto.PaiementDto;
import com.immogest.ms.rentservice.dto.PaiementRequest;
import com.immogest.ms.rentservice.dto.ReversementDto;
import com.immogest.ms.rentservice.dto.ReversementRequest;
import com.immogest.ms.rentservice.dto.ScheduleCreatedDto;
import com.immogest.ms.rentservice.dto.SoldeAppelDto;
import com.immogest.ms.rentservice.security.OwnershipGuard;
import com.immogest.ms.rentservice.service.AppelLoyerService;
import com.immogest.ms.rentservice.service.AppelLoyerService.EmittedAppelResult;
import com.immogest.ms.rentservice.service.ImpayeService;
import com.immogest.ms.rentservice.service.PaiementService;
import com.immogest.ms.rentservice.service.ReversementService;
import com.immogest.ms.rentservice.service.ReversementService.PreparedReversementResult;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/rents")
public class RentController {

    private final AppelLoyerService appelLoyerService;
    private final PaiementService paiementService;
    private final ImpayeService impayeService;
    private final ReversementService reversementService;

    public RentController(
        AppelLoyerService appelLoyerService,
        PaiementService paiementService,
        ImpayeService impayeService,
        ReversementService reversementService
    ) {
        this.appelLoyerService = appelLoyerService;
        this.paiementService = paiementService;
        this.impayeService = impayeService;
        this.reversementService = reversementService;
    }

    @PostMapping("/schedules")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'SERVICE')")
    public ResponseEntity<ScheduleCreatedDto> createSchedule(@Valid @RequestBody CreateScheduleRequest request) {
        ScheduleCreatedDto result = appelLoyerService.createSchedule(request);
        HttpStatus status = result.alreadyExisted() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(result);
    }

    @PostMapping("/appels")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'COMPTABLE')")
    public ResponseEntity<AppelLoyerDto> emettreAppel(@Valid @RequestBody AppelLoyerRequest request) {
        EmittedAppelResult result = appelLoyerService.emettreAppel(request);
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result.dto());
    }

    @GetMapping("/loyers")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'COMPTABLE', 'PROPRIETAIRE', 'LOCATAIRE')")
    public ResponseEntity<Page<AppelLoyerDto>> listLoyers(
        @RequestParam(value = "bailId", required = false) Long bailId,
        @RequestParam(value = "page", defaultValue = "0") int page,
        @RequestParam(value = "size", defaultValue = "20") int size,
        Authentication auth
    ) {
        Page<AppelLoyerDto> result = appelLoyerService.listLoyers(bailId, PageRequest.of(page, size));
        OwnershipGuard.checkAppelPage(auth, result);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/paiements")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'COMPTABLE', 'LOCATAIRE')")
    public ResponseEntity<PaiementDto> enregistrerPaiement(@Valid @RequestBody PaiementRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(paiementService.enregistrerPaiement(request));
    }

    @GetMapping("/appels/{id}/solde")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'COMPTABLE', 'PROPRIETAIRE', 'LOCATAIRE')")
    public ResponseEntity<SoldeAppelDto> getSoldeAppel(@PathVariable("id") Long id) {
        return ResponseEntity.ok(paiementService.getSoldeAppel(id));
    }

    @PostMapping("/impayes/detecter")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'COMPTABLE')")
    public ResponseEntity<List<DossierImpayeDto>> detecterImpayes(
        @RequestParam(value = "dateReference", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateReference
    ) {
        return ResponseEntity.ok(impayeService.detecterImpayes(dateReference));
    }

    @PostMapping("/impayes/{id}/garantie")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'COMPTABLE')")
    public ResponseEntity<DossierImpayeDto> declarerGarantieSoap(@PathVariable("id") Long id) {
        return ResponseEntity.ok(impayeService.declarerGarantieSoap(id));
    }

    @GetMapping("/impayes")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'COMPTABLE', 'PROPRIETAIRE')")
    public ResponseEntity<List<DossierImpayeDto>> listImpayes(@RequestParam("bailId") Long bailId) {
        return ResponseEntity.ok(impayeService.listImpayesByBail(bailId));
    }

    @PostMapping("/reversements")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'COMPTABLE')")
    public ResponseEntity<ReversementDto> preparerReversement(@Valid @RequestBody ReversementRequest request) {
        PreparedReversementResult result = reversementService.preparerReversement(request);
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result.dto());
    }

    @PatchMapping("/reversements/{id}/verser")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPTABLE')")
    public ResponseEntity<ReversementDto> verserReversement(@PathVariable("id") Long id) {
        return ResponseEntity.ok(reversementService.verserReversement(id));
    }

    @GetMapping("/reversements")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'COMPTABLE', 'PROPRIETAIRE')")
    public ResponseEntity<List<ReversementDto>> listReversements(
        @RequestParam("proprietaireId") Long proprietaireId,
        Authentication auth
    ) {
        OwnershipGuard.checkProprietaireId(auth, proprietaireId);
        return ResponseEntity.ok(reversementService.listByProprietaire(proprietaireId));
    }
}
