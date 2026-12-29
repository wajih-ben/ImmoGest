package com.immogest.ms.incidentservice.dto;

public record IncidentTriageSuggestion(
    String gravite,
    String graviteRm05,
    String categorie,
    boolean rm05AlerteGrave,
    String consignesSecurite,
    String preDiagnostic,
    String source
) {}
