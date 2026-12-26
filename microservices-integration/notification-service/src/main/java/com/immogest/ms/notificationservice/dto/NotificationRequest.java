package com.immogest.ms.notificationservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record NotificationRequest(
    @NotNull(message = "destinataireId est obligatoire")
    Long destinataireId,
    String role,
    @NotBlank(message = "canal est obligatoire")
    String canal,
    @NotBlank(message = "typeEvenement est obligatoire")
    String typeEvenement,
    @NotBlank(message = "titre est obligatoire")
    String titre,
    @NotBlank(message = "contenu est obligatoire")
    String contenu,
    String destinataireEmail
) {
}
