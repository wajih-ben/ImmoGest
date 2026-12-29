package com.immogest.web.ai;

import com.fasterxml.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * AI listing description (FR/EN) and rent estimation (MAD) service for GESTIONNAIRE.
 * Uses OpenAiClient when OPENAI_API_KEY is configured and reachable, and falls back
 * deterministically to a Moroccan market heuristic when unconfigured or unreachable.
 */
public class PropertyListingAiService {

    public record ListingInput(
            String type,
            String ville,
            String quartier,
            String rue,
            BigDecimal surface,
            Integer nbPieces,
            BigDecimal charges,
            Integer etage,
            boolean ascenseur,
            boolean balcon,
            BigDecimal surfaceJardin,
            boolean garage,
            String activiteAutorisee,
            boolean vitrine
    ) {
    }

    public record ListingSuggestion(
            String descriptionFr,
            String descriptionEn,
            BigDecimal estimatedRentMad,
            BigDecimal rentMinMad,
            BigDecimal rentMaxMad,
            String rationale,
            String source
    ) {
    }

    private static final String SYSTEM_PROMPT = """
            You are a Moroccan real-estate rental specialist for ImmoGest.
            Given property characteristics, return a strict JSON object with exactly these keys:
            - "descriptionFr": polished rental listing description in French (2-3 sentences, no markdown).
            - "descriptionEn": polished rental listing description in English (2-3 sentences, no markdown).
            - "estimatedRentMad": realistic monthly rent estimate in Moroccan Dirhams (MAD, integer/number).
            - "rentMinMad": lower bound of monthly rent in MAD (number <= estimatedRentMad).
            - "rentMaxMad": upper bound of monthly rent in MAD (number >= estimatedRentMad).
            - "rationale": concise 1-sentence French justification of the rent estimate.
            """;

    private final OpenAiClient openAiClient;

    public PropertyListingAiService() {
        this(new OpenAiClient());
    }

    public PropertyListingAiService(OpenAiClient openAiClient) {
        this.openAiClient = openAiClient;
    }

    public ListingSuggestion suggest(ListingInput input) {
        ListingInput safe = input == null
                ? new ListingInput("APPARTEMENT", null, null, null, null, null, null, null, false, false, null, false, null, false)
                : input;

        return openAiClient
                .chatWithFailover(SYSTEM_PROMPT, buildUserPrompt(safe), PropertyListingAiService::parseAiResponse)
                .orElseGet(() -> deterministicFallback(safe));
    }

    private static String buildUserPrompt(ListingInput input) {
        StringBuilder sb = new StringBuilder();
        sb.append("Type: ").append(nonBlankOr(input.type(), "APPARTEMENT")).append('\n');
        sb.append("Ville: ").append(nonBlankOr(input.ville(), "Non précisée")).append('\n');
        if (isNotBlank(input.quartier())) {
            sb.append("Quartier: ").append(input.quartier().trim()).append('\n');
        }
        if (isNotBlank(input.rue())) {
            sb.append("Rue: ").append(input.rue().trim()).append('\n');
        }
        if (input.surface() != null) {
            sb.append("Surface (m2): ").append(input.surface().toPlainString()).append('\n');
        }
        if (input.nbPieces() != null) {
            sb.append("Pièces: ").append(input.nbPieces()).append('\n');
        }
        if (input.charges() != null) {
            sb.append("Charges (MAD): ").append(input.charges().toPlainString()).append('\n');
        }
        String normalizedType = normalizeType(input.type());
        if ("APPARTEMENT".equals(normalizedType)) {
            if (input.etage() != null) {
                sb.append("Étage: ").append(input.etage()).append('\n');
            }
            sb.append("Ascenseur: ").append(input.ascenseur() ? "oui" : "non").append('\n');
            sb.append("Balcon: ").append(input.balcon() ? "oui" : "non").append('\n');
        } else if ("MAISON".equals(normalizedType)) {
            if (input.surfaceJardin() != null) {
                sb.append("Surface jardin (m2): ").append(input.surfaceJardin().toPlainString()).append('\n');
            }
            sb.append("Garage: ").append(input.garage() ? "oui" : "non").append('\n');
        } else if ("LOCAL".equals(normalizedType)) {
            if (isNotBlank(input.activiteAutorisee())) {
                sb.append("Activité autorisée: ").append(input.activiteAutorisee().trim()).append('\n');
            }
            sb.append("Vitrine: ").append(input.vitrine() ? "oui" : "non").append('\n');
        }
        return sb.toString();
    }

    private static Optional<ListingSuggestion> parseAiResponse(JsonNode node, String provider) {
        String fr = textOrNull(node, "descriptionFr");
        String en = textOrNull(node, "descriptionEn");
        BigDecimal est = positiveDecimalOrNull(node.get("estimatedRentMad"));
        if (fr == null || en == null || est == null) {
            return Optional.empty();
        }
        BigDecimal roundedEst = est.setScale(0, RoundingMode.HALF_UP);
        BigDecimal min = positiveDecimalOrNull(node.get("rentMinMad"));
        BigDecimal max = positiveDecimalOrNull(node.get("rentMaxMad"));
        if (min == null || min.compareTo(roundedEst) > 0) {
            min = roundedEst.multiply(new BigDecimal("0.90")).setScale(0, RoundingMode.HALF_UP);
        } else {
            min = min.setScale(0, RoundingMode.HALF_UP);
        }
        if (max == null || max.compareTo(roundedEst) < 0) {
            max = roundedEst.multiply(new BigDecimal("1.10")).setScale(0, RoundingMode.HALF_UP);
        } else {
            max = max.setScale(0, RoundingMode.HALF_UP);
        }
        String rationale = textOrNull(node, "rationale");
        if (rationale == null) {
            rationale = "nvidia".equals(provider)
                    ? "Estimation générée par NVIDIA AI selon les caractéristiques du bien."
                    : "Estimation générée par OpenAI selon les caractéristiques du bien.";
        }
        String source = (provider != null && !provider.isBlank()) ? provider : "openai";
        return Optional.of(new ListingSuggestion(fr, en, roundedEst, min, max, rationale, source));
    }

    static ListingSuggestion deterministicFallback(ListingInput input) {
        String type = normalizeType(input.type());
        String ville = nonBlankOr(input.ville(), "Maroc");
        String quartier = isNotBlank(input.quartier()) ? input.quartier().trim() : null;
        BigDecimal surface = (input.surface() != null && input.surface().compareTo(BigDecimal.ZERO) > 0)
                ? input.surface()
                : new BigDecimal("70");
        int pieces = (input.nbPieces() != null && input.nbPieces() > 0) ? input.nbPieces() : 2;

        double basePerSqm = cityBaseRatePerSqm(ville);
        if ("MAISON".equals(type)) {
            basePerSqm *= 1.12;
        } else if ("LOCAL".equals(type)) {
            basePerSqm *= 1.25;
        }

        double multiplier = 1.0;
        if ("APPARTEMENT".equals(type)) {
            if (input.ascenseur()) {
                multiplier += 0.05;
            }
            if (input.balcon()) {
                multiplier += 0.04;
            }
        } else if ("MAISON".equals(type)) {
            if (input.garage()) {
                multiplier += 0.06;
            }
            if (input.surfaceJardin() != null && input.surfaceJardin().compareTo(BigDecimal.ZERO) > 0) {
                multiplier += 0.08;
            }
        } else if ("LOCAL".equals(type)) {
            if (input.vitrine()) {
                multiplier += 0.08;
            }
        }

        double rawRent = surface.doubleValue() * basePerSqm * multiplier;
        long rounded50 = Math.max(1000L, Math.round(rawRent / 50.0) * 50L);
        BigDecimal est = BigDecimal.valueOf(rounded50);
        BigDecimal min = BigDecimal.valueOf(Math.max(800L, Math.round((rounded50 * 0.90) / 50.0) * 50L));
        BigDecimal max = BigDecimal.valueOf(Math.round((rounded50 * 1.10) / 50.0) * 50L);

        String locationFr = quartier != null ? quartier + ", " + ville : ville;
        String locationEn = locationFr;
        String surfaceLabel = surface.stripTrailingZeros().toPlainString();

        List<String> perksFr = new ArrayList<>();
        List<String> perksEn = new ArrayList<>();
        if ("APPARTEMENT".equals(type)) {
            if (input.etage() != null) {
                perksFr.add("situé au " + input.etage() + (input.etage() == 1 ? "er" : "e") + " étage");
                perksEn.add("located on floor " + input.etage());
            }
            if (input.ascenseur()) {
                perksFr.add("avec ascenseur");
                perksEn.add("with elevator");
            }
            if (input.balcon()) {
                perksFr.add("doté d'un balcon");
                perksEn.add("featuring a balcony");
            }
        } else if ("MAISON".equals(type)) {
            if (input.surfaceJardin() != null && input.surfaceJardin().compareTo(BigDecimal.ZERO) > 0) {
                String j = input.surfaceJardin().stripTrailingZeros().toPlainString();
                perksFr.add("avec un jardin de " + j + " m²");
                perksEn.add("with a " + j + " sqm garden");
            }
            if (input.garage()) {
                perksFr.add("incluant un garage");
                perksEn.add("including a private garage");
            }
        } else if ("LOCAL".equals(type)) {
            if (input.vitrine()) {
                perksFr.add("avec vitrine sur rue");
                perksEn.add("with street-facing display window");
            }
            if (isNotBlank(input.activiteAutorisee())) {
                perksFr.add("adapté pour " + input.activiteAutorisee().trim());
                perksEn.add("suitable for " + input.activiteAutorisee().trim());
            }
        }

        String typeFr = switch (type) {
            case "MAISON" -> "Maison";
            case "LOCAL" -> "Local commercial";
            default -> "Appartement";
        };
        String typeEn = switch (type) {
            case "MAISON" -> "House";
            case "LOCAL" -> "Commercial space";
            default -> "Apartment";
        };

        String perksSentenceFr = perksFr.isEmpty() ? "" : " (" + String.join(", ", perksFr) + ")";
        String perksSentenceEn = perksEn.isEmpty() ? "" : " (" + String.join(", ", perksEn) + ")";

        String descFr = String.format(
                "%s de %s m² et %d pièces à louer à %s%s. Ce bien offre un cadre fonctionnel et lumineux, idéal pour une location longue durée.",
                typeFr, surfaceLabel, pieces, locationFr, perksSentenceFr
        );
        String descEn = String.format(
                "%s of %s sqm with %d rooms for rent in %s%s. Well-proportioned and bright, ideal for a long-term lease.",
                typeEn, surfaceLabel, pieces, locationEn, perksSentenceEn
        );
        String rationale = String.format(
                "Estimation locale basée sur la surface (%s m²), le type (%s) et le marché de %s.",
                surfaceLabel, typeFr.toLowerCase(Locale.ROOT), ville
        );

        return new ListingSuggestion(descFr, descEn, est, min, max, rationale, "fallback");
    }

    private static double cityBaseRatePerSqm(String ville) {
        String lower = ville.toLowerCase(Locale.ROOT);
        if (lower.contains("casablanca") || lower.contains("rabat")) {
            return 95.0;
        }
        if (lower.contains("tanger") || lower.contains("marrakech")) {
            return 75.0;
        }
        if (lower.contains("meknes") || lower.contains("meknès")
                || lower.contains("fes") || lower.contains("fès")
                || lower.contains("agadir") || lower.contains("kenitra")
                || lower.contains("kénitra") || lower.contains("oujda")) {
            return 55.0;
        }
        return 60.0;
    }

    private static String normalizeType(String type) {
        if (type == null || type.isBlank()) {
            return "APPARTEMENT";
        }
        String upper = type.trim().toUpperCase(Locale.ROOT);
        if ("MAISON".equals(upper) || "VILLA".equals(upper)) {
            return "MAISON";
        }
        if ("LOCAL".equals(upper) || "LOCAL_COMMERCIAL".equals(upper)) {
            return "LOCAL";
        }
        return "APPARTEMENT";
    }

    private static String textOrNull(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || !value.isTextual()) {
            return null;
        }
        String trimmed = value.asText().trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static BigDecimal positiveDecimalOrNull(JsonNode node) {
        if (node == null || !node.isNumber()) {
            return null;
        }
        BigDecimal value = node.decimalValue();
        return value.compareTo(BigDecimal.ZERO) > 0 ? value : null;
    }

    private static boolean isNotBlank(String value) {
        return value != null && !value.isBlank();
    }

    private static String nonBlankOr(String value, String fallback) {
        return isNotBlank(value) ? value.trim() : fallback;
    }
}
