package com.immogest.ms.notificationservice.controller;

import com.immogest.ms.notificationservice.dto.NotificationDto;
import com.immogest.ms.notificationservice.dto.NotificationRequest;
import com.immogest.ms.notificationservice.service.NotificationService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'COMPTABLE', 'TECHNICIEN')")
    public ResponseEntity<NotificationDto> envoyer(@Valid @RequestBody NotificationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(notificationService.envoyerNotification(request));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<NotificationDto>> lister(
        @RequestParam Long destinataireId,
        @RequestParam(defaultValue = "false") boolean nonLuesSeulement
    ) {
        return ResponseEntity.ok(notificationService.listNotifications(destinataireId, nonLuesSeulement));
    }

    @PatchMapping("/{id}/lire")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<NotificationDto> marquerCommeLue(@PathVariable String id) {
        return ResponseEntity.ok(notificationService.marquerCommeLue(id));
    }
}
