package com.immogest.ms.rentservice.controller;

import com.immogest.ms.rentservice.dto.AppelLoyerDto;
import com.immogest.ms.rentservice.dto.AppelLoyerRequest;
import com.immogest.ms.rentservice.dto.CreateScheduleRequest;
import com.immogest.ms.rentservice.dto.ScheduleCreatedDto;
import com.immogest.ms.rentservice.service.AppelLoyerService;
import com.immogest.ms.rentservice.service.AppelLoyerService.EmittedAppelResult;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/rents")
public class RentController {

    private final AppelLoyerService appelLoyerService;

    public RentController(AppelLoyerService appelLoyerService) {
        this.appelLoyerService = appelLoyerService;
    }

    @PostMapping("/schedules")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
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
        @RequestParam Long bailId,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(appelLoyerService.listLoyers(bailId, PageRequest.of(page, size)));
    }
}
