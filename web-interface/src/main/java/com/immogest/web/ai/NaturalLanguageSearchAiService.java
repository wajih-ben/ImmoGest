package com.immogest.web.ai;

import com.fasterxml.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Natural-language search query parser for /biens (Feature 2).
 * Uses OpenAiClient when configured/reachable, with deterministic French/English fallback.
 */
public class NaturalLanguageSearchAiService {

    public record ParsedSearchFilters(
            String ville,
            String quartier,
            String codeType,
            BigDecimal surfaceMin,
            BigDecimal surfaceMax,
            BigDecimal loyerMin,
            BigDecimal loyerMax,
            String source
    ) {
        public boolean hasAnyFilter() {
            return ville != null || quartier != null || codeType != null
                    || surfaceMin != null || surfaceMax != null
                    || loyerMin != null || loyerMax != null;
        }
    }

    private static final String SYSTEM_PROMPT = """
            You parse Moroccan real-estate rental search queries into structured filter parameters.
            Return a strict JSON object with these exact keys (use null when not mentioned):
            - "ville": city name in Morocco (e.g. "Casablanca", "Rabat", "Meknès", "Tanger", "Marrakech", "Fès", "Agadir") or null
            - "quartier": neighborhood name (e.g. "Maarif", "Agdal", "Gauthier", "Hamria") or null
            - "codeType": one of "APPARTEMENT", "MAISON", "VILLA", "LOCAL", "T1", "T2", "T3", "T4", or null
            - "surfaceMin": minimum surface in m2 (non-negative number) or null
            - "surfaceMax": maximum surface in m2 (non-negative number) or null
            - "loyerMin": minimum monthly rent in MAD (non-negative number) or null
            - "loyerMax": maximum monthly rent in MAD (non-negative number) or null
            """;

    private static final List<Map.Entry<String, String>> KNOWN_CITIES = List.of(
            Map.entry("casablanca", "Casablanca"),
            Map.entry("casa", "Casablanca"),
            Map.entry("rabat", "Rabat"),
            Map.entry("meknes", "Meknès"),
            Map.entry("meknès", "Meknès"),
            Map.entry("fes", "Fès"),
            Map.entry("fès", "Fès"),
            Map.entry("tanger", "Tanger"),
            Map.entry("tangier", "Tanger"),
            Map.entry("marrakech", "Marrakech"),
            Map.entry("agadir", "Agadir"),
            Map.entry("kenitra", "Kénitra"),
            Map.entry("kénitra", "Kénitra"),
            Map.entry("oujda", "Oujda"),
            Map.entry("sale", "Salé"),
            Map.entry("salé", "Salé"),
            Map.entry("temara", "Témara"),
            Map.entry("témara", "Témara"),
            Map.entry("mohammedia", "Mohammedia")
    );

    private static final List<Map.Entry<String, String>> KNOWN_NEIGHBORHOODS = List.of(
            Map.entry("maarif", "Maarif"),
            Map.entry("gauthier", "Gauthier"),
            Map.entry("anfa", "Anfa"),
            Map.entry("bourgogne", "Bourgogne"),
            Map.entry("racine", "Racine"),
            Map.entry("agdal", "Agdal"),
            Map.entry("hassan", "Hassan"),
            Map.entry("hay riad", "Hay Riad"),
            Map.entry("souissi", "Souissi"),
            Map.entry("hamria", "Hamria"),
            Map.entry("gueliz", "Guéliz"),
            Map.entry("guéliz", "Guéliz"),
            Map.entry("hivernage", "Hivernage"),
            Map.entry("malabata", "Malabata")
    );

    private static final Pattern RENT_BETWEEN = Pattern.compile(
            "(?:entre|from)\\s+(\\d{3,6})\\s+(?:et|à|a|-|and|to)\\s+(\\d{3,6})\\s*(?:mad|dh|dhs)?");
    private static final Pattern RENT_MAX = Pattern.compile(
            "(?:sous|moins de|max|maximum|jusqu'?[àa]|budget|under|below|<=|<)\\s*(\\d{3,6})\\s*(?:mad|dh|dhs)?");
    private static final Pattern RENT_MIN = Pattern.compile(
            "(?:[àa] partir de|plus de|au moins|min|minimum|>=|>)\\s*(\\d{3,6})\\s*(?:mad|dh|dhs)");
    private static final Pattern RENT_PLAIN = Pattern.compile(
            "(\\d{3,6})\\s*(?:mad|dh|dhs)");

    private static final Pattern SURFACE_BETWEEN = Pattern.compile(
            "(?:entre|from)\\s+(\\d{2,4})\\s+(?:et|à|a|-|and|to)\\s+(\\d{2,4})\\s*(?:m2|m²|sqm)");
    private static final Pattern SURFACE_MAX = Pattern.compile(
            "(?:sous|moins de|max|maximum|under|below|<=|<)\\s*(\\d{2,4})\\s*(?:m2|m²|sqm)");
    private static final Pattern SURFACE_MIN = Pattern.compile(
            "(?:plus de|au moins|min|minimum|[àa] partir de|>=|>)\\s*(\\d{2,4})\\s*(?:m2|m²|sqm)");
    private static final Pattern SURFACE_PLAIN = Pattern.compile(
            "(\\d{2,4})\\s*(?:m2|m²|sqm)");

    private static final Pattern EXPLICIT_T_TYPE = Pattern.compile("\\b(t[1-5])\\b");

    private final OpenAiClient openAiClient;

    public NaturalLanguageSearchAiService() {
        this(new OpenAiClient());
    }

    public NaturalLanguageSearchAiService(OpenAiClient openAiClient) {
        this.openAiClient = openAiClient;
    }

    public ParsedSearchFilters parse(String naturalLanguageQuery) {
        if (naturalLanguageQuery == null || naturalLanguageQuery.isBlank()) {
            return new ParsedSearchFilters(null, null, null, null, null, null, null, "none");
        }
        String trimmed = naturalLanguageQuery.trim();
        if (trimmed.length() > 300) {
            trimmed = trimmed.substring(0, 300);
        }

        Optional<OpenAiClient.ChatJsonResult> aiResult = openAiClient.chatJsonWithProvider(SYSTEM_PROMPT, trimmed);
        if (aiResult.isPresent()) {
            return fromJson(aiResult.get().json(), aiResult.get().provider());
        }
        return parseFallback(trimmed);
    }

    private static ParsedSearchFilters fromJson(JsonNode node, String provider) {
        String ville = cleanText(node.get("ville"));
        String quartier = cleanText(node.get("quartier"));
        String codeType = cleanText(node.get("codeType"));
        if (codeType != null) {
            codeType = codeType.toUpperCase(Locale.ROOT);
        }
        BigDecimal surfaceMin = nonNegativeDecimal(node.get("surfaceMin"));
        BigDecimal surfaceMax = nonNegativeDecimal(node.get("surfaceMax"));
        if (surfaceMin != null && surfaceMax != null && surfaceMin.compareTo(surfaceMax) > 0) {
            BigDecimal tmp = surfaceMin;
            surfaceMin = surfaceMax;
            surfaceMax = tmp;
        }
        BigDecimal loyerMin = nonNegativeDecimal(node.get("loyerMin"));
        BigDecimal loyerMax = nonNegativeDecimal(node.get("loyerMax"));
        if (loyerMin != null && loyerMax != null && loyerMin.compareTo(loyerMax) > 0) {
            BigDecimal tmp = loyerMin;
            loyerMin = loyerMax;
            loyerMax = tmp;
        }
        String source = (provider != null && !provider.isBlank()) ? provider : "openai";
        return new ParsedSearchFilters(ville, quartier, codeType, surfaceMin, surfaceMax, loyerMin, loyerMax, source);
    }

    static ParsedSearchFilters parseFallback(String query) {
        String lower = query.toLowerCase(Locale.ROOT);

        String ville = null;
        for (Map.Entry<String, String> entry : KNOWN_CITIES) {
            if (containsWord(lower, entry.getKey())) {
                ville = entry.getValue();
                break;
            }
        }

        String quartier = null;
        for (Map.Entry<String, String> entry : KNOWN_NEIGHBORHOODS) {
            if (containsWord(lower, entry.getKey())) {
                quartier = entry.getValue();
                break;
            }
        }

        String codeType = detectCodeType(lower);

        BigDecimal surfaceMin = null;
        BigDecimal surfaceMax = null;
        String rentQuery = lower;
        Matcher smBetween = SURFACE_BETWEEN.matcher(lower);
        if (smBetween.find()) {
            surfaceMin = new BigDecimal(smBetween.group(1));
            surfaceMax = new BigDecimal(smBetween.group(2));
            rentQuery = smBetween.replaceAll(" ");
        } else {
            Matcher smMax = SURFACE_MAX.matcher(lower);
            if (smMax.find()) {
                surfaceMax = new BigDecimal(smMax.group(1));
                rentQuery = smMax.replaceAll(" ");
            }
            Matcher smMin = SURFACE_MIN.matcher(rentQuery);
            if (smMin.find()) {
                surfaceMin = new BigDecimal(smMin.group(1));
                rentQuery = smMin.replaceAll(" ");
            } else if (surfaceMax == null) {
                Matcher smPlain = SURFACE_PLAIN.matcher(rentQuery);
                if (smPlain.find()) {
                    surfaceMin = new BigDecimal(smPlain.group(1));
                    rentQuery = smPlain.replaceAll(" ");
                }
            }
        }

        BigDecimal loyerMin = null;
        BigDecimal loyerMax = null;
        Matcher lmBetween = RENT_BETWEEN.matcher(rentQuery);
        if (lmBetween.find()) {
            loyerMin = new BigDecimal(lmBetween.group(1));
            loyerMax = new BigDecimal(lmBetween.group(2));
        } else {
            Matcher lmMax = RENT_MAX.matcher(rentQuery);
            if (lmMax.find()) {
                loyerMax = new BigDecimal(lmMax.group(1));
            }
            Matcher lmMin = RENT_MIN.matcher(rentQuery);
            if (lmMin.find()) {
                loyerMin = new BigDecimal(lmMin.group(1));
            } else if (loyerMax == null) {
                Matcher lmPlain = RENT_PLAIN.matcher(rentQuery);
                if (lmPlain.find()) {
                    loyerMax = new BigDecimal(lmPlain.group(1));
                }
            }
        }

        if (surfaceMin != null && surfaceMax != null && surfaceMin.compareTo(surfaceMax) > 0) {
            BigDecimal tmp = surfaceMin;
            surfaceMin = surfaceMax;
            surfaceMax = tmp;
        }
        if (loyerMin != null && loyerMax != null && loyerMin.compareTo(loyerMax) > 0) {
            BigDecimal tmp = loyerMin;
            loyerMin = loyerMax;
            loyerMax = tmp;
        }

        return new ParsedSearchFilters(ville, quartier, codeType, surfaceMin, surfaceMax, loyerMin, loyerMax, "fallback");
    }

    private static String detectCodeType(String lower) {
        Matcher tMatcher = EXPLICIT_T_TYPE.matcher(lower);
        if (tMatcher.find()) {
            return tMatcher.group(1).toUpperCase(Locale.ROOT);
        }
        if (lower.contains("villa")) {
            return "VILLA";
        }
        if (lower.contains("maison") || lower.contains("house")) {
            return "MAISON";
        }
        if (lower.contains("local") || lower.contains("bureau")
                || lower.contains("commerce") || lower.contains("commercial")
                || lower.contains("magasin")) {
            return "LOCAL";
        }
        if (lower.contains("appartement") || lower.contains("appart")
                || lower.contains("apartment") || lower.contains("studio")) {
            return "APPARTEMENT";
        }
        return null;
    }

    private static boolean containsWord(String text, String word) {
        return Pattern.compile("(?<![\\p{L}])" + Pattern.quote(word) + "(?![\\p{L}])").matcher(text).find();
    }

    private static String cleanText(JsonNode node) {
        if (node == null || node.isNull() || !node.isTextual()) {
            return null;
        }
        String trimmed = node.asText().trim();
        if (trimmed.isEmpty() || "null".equalsIgnoreCase(trimmed)) {
            return null;
        }
        return trimmed.length() > 100 ? trimmed.substring(0, 100) : trimmed;
    }

    private static BigDecimal nonNegativeDecimal(JsonNode node) {
        if (node == null || node.isNull() || !node.isNumber()) {
            return null;
        }
        BigDecimal value = node.decimalValue();
        return value.signum() >= 0 ? value : null;
    }
}
