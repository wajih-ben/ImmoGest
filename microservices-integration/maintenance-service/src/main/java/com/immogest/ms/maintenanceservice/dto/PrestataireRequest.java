package com.immogest.ms.maintenanceservice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PrestataireRequest(
    @NotBlank(message = "Le nom est obligatoire")
    @Size(max = 150)
    String nom,

    @NotBlank(message = "La spécialité est obligatoire")
    @Size(max = 100)
    String specialite,

    @NotBlank(message = "L'email est obligatoire")
    @Email(message = "Format d'email invalide")
    @Size(max = 150)
    String email,

    @Size(max = 30)
    String telephone
) {}
