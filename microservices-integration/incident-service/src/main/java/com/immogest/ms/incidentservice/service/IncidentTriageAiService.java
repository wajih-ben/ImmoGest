package com.immogest.ms.incidentservice.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.immogest.ms.incidentservice.dto.IncidentTriageRequest;
import com.immogest.ms.incidentservice.dto.IncidentTriageSuggestion;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class IncidentTriageAiService {

    public record ApiResponse(int status, String body) {}

    @FunctionalInterface
    public interface Transport {
        ApiResponse postJson(String url, String apiKey, String jsonPayload);
    }

    private static final Logger LOGGER = LoggerFactory.getLogger(IncidentTriageAiService.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Set<String> CATEGORIES_GRAVES_RM05 = Set.of("DEGAT_EAUX", "FUITE_GAZ", "PANNE_ELEC");
    private static final Set<String> ALLOWED_CATEGORIES = Set.of(
        "FUITE_GAZ", "DEGAT_EAUX", "PANNE_ELEC", "CHAUFFAGE", "SERRURERIE", "PLOMBERIE", "AUTRE"
    );
    private static final Set<String> ALLOWED_GRAVITES = Set.of("CRITIQUE", "HAUTE", "NORMALE");

    private static final String SYSTEM_PROMPT = """
        You are a residential property maintenance triage assistant for ImmoGest (RM-05).
        Analyze the incident description and return a strict JSON object with these exact keys:
        - "gravite": one of "CRITIQUE", "HAUTE", "NORMALE"
        - "categorie": one of "FUITE_GAZ", "DEGAT_EAUX", "PANNE_ELEC", "CHAUFFAGE", "SERRURERIE", "PLOMBERIE", "AUTRE"
        - "consignesSecurite": 1-2 clear safety instructions in French for the tenant
        - "preDiagnostic": concise 1-sentence technical pre-diagnosis in French
        """;

    private static final String DEFAULT_OPENAI_BASE_URL = "https://api.openai.com/v1";
    private static final String DEFAULT_OPENAI_MODEL = "gpt-4o-mini";
    private static final String DEFAULT_NVIDIA_BASE_URL = "https://integrate.api.nvidia.com/v1";
    private static final String DEFAULT_NVIDIA_MODEL = "nvidia/nemotron-3.5-lightning-30b-a3b";

    private final String apiKey;
    private final String baseUrl;
    private final String model;
    private final String nvidiaApiKey;
    private final String nvidiaBaseUrl;
    private final String nvidiaModel;
    private final Transport transport;

    @Autowired
    public IncidentTriageAiService(
        @Value("${OPENAI_API_KEY:}") String apiKey,
        @Value("${OPENAI_BASE_URL:https://api.openai.com/v1}") String baseUrl,
        @Value("${OPENAI_MODEL:gpt-4o-mini}") String model,
        @Value("${NVIDIA_API_KEY:}") String nvidiaApiKey,
        @Value("${NVIDIA_BASE_URL:https://integrate.api.nvidia.com/v1}") String nvidiaBaseUrl,
        @Value("${NVIDIA_MODEL:nvidia/nemotron-3.5-lightning-30b-a3b}") String nvidiaModel
    ) {
        this(
            resolveEnvValue(apiKey, "OPENAI_API_KEY"),
            baseUrl,
            model,
            resolveEnvValue(nvidiaApiKey, "NVIDIA_API_KEY"),
            resolveEnvValue(nvidiaBaseUrl, "NVIDIA_BASE_URL"),
            resolveEnvValue(nvidiaModel, "NVIDIA_MODEL"),
            new HttpTransport()
        );
    }

    private static String resolveEnvValue(String configured, String envKey) {
        if (configured != null && !configured.isBlank()) {
            return configured;
        }
        String sysEnv = System.getenv(envKey);
        if (sysEnv != null && !sysEnv.isBlank()) {
            return sysEnv.trim();
        }
        for (Path path : List.of(
            Path.of(".env.local"), Path.of(".env"),
            Path.of("..", ".env.local"), Path.of("..", ".env"),
            Path.of("..", "..", ".env.local"), Path.of("..", "..", ".env")
        )) {
            if (!Files.isRegularFile(path)) {
                continue;
            }
            try {
                for (String rawLine : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                    String line = rawLine.trim();
                    if (!line.isEmpty() && line.charAt(0) == '\uFEFF') {
                        line = line.substring(1).trim();
                    }
                    if (!line.startsWith("#") && line.contains("=")) {
                        int eq = line.indexOf('=');
                        if (envKey.equals(line.substring(0, eq).trim())) {
                            String val = line.substring(eq + 1).trim();
                            if ((val.startsWith("\"") && val.endsWith("\"") && val.length() >= 2)
                                || (val.startsWith("'") && val.endsWith("'") && val.length() >= 2)) {
                                val = val.substring(1, val.length() - 1).trim();
                            }
                            if (!val.isBlank()) {
                                return val;
                            }
                        }
                    }
                }
            } catch (IOException ignored) {
                // Ignore unreadable env files
            }
        }
        return configured;
    }

    public IncidentTriageAiService(String apiKey, String baseUrl, String model, Transport transport) {
        this(apiKey, baseUrl, model, null, DEFAULT_NVIDIA_BASE_URL, DEFAULT_NVIDIA_MODEL, transport);
    }

    public IncidentTriageAiService(
        String apiKey,
        String baseUrl,
        String model,
        String nvidiaApiKey,
        String nvidiaBaseUrl,
        String nvidiaModel,
        Transport transport
    ) {
        this.apiKey = apiKey;
        this.baseUrl = normalizeBaseUrl(baseUrl, DEFAULT_OPENAI_BASE_URL);
        this.model = (model == null || model.isBlank()) ? DEFAULT_OPENAI_MODEL : model.trim();
        this.nvidiaApiKey = nvidiaApiKey;
        this.nvidiaBaseUrl = normalizeBaseUrl(nvidiaBaseUrl, DEFAULT_NVIDIA_BASE_URL);
        this.nvidiaModel = (nvidiaModel == null || nvidiaModel.isBlank()) ? DEFAULT_NVIDIA_MODEL : nvidiaModel.trim();
        this.transport = transport;
    }

    private static String normalizeBaseUrl(String raw, String fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String trimmed = raw.trim();
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }

    public IncidentTriageSuggestion analyze(IncidentTriageRequest request) {
        String description = request.description().trim();
        String hint = request.categorieOptionnelle();

        Optional<JsonNode> openAiJson = callChatCompletions("OpenAI", baseUrl, apiKey, model, description, hint, false);
        if (openAiJson.isPresent()) {
            Optional<IncidentTriageSuggestion> parsed = parseAiResponse(openAiJson.get(), "openai");
            if (parsed.isPresent()) {
                return parsed.get();
            }
        }

        Optional<JsonNode> nvidiaJson = callChatCompletions(
            "NVIDIA", nvidiaBaseUrl, nvidiaApiKey, nvidiaModel, description, hint, true
        );
        if (nvidiaJson.isPresent()) {
            Optional<IncidentTriageSuggestion> parsed = parseAiResponse(nvidiaJson.get(), "nvidia");
            if (parsed.isPresent()) {
                return parsed.get();
            }
        }

        return deterministicFallback(description, hint);
    }

    private Optional<JsonNode> callChatCompletions(
        String providerLabel,
        String targetBaseUrl,
        String targetApiKey,
        String targetModel,
        String description,
        String hint,
        boolean isNvidia
    ) {
        if (targetApiKey == null || targetApiKey.isBlank() || targetApiKey.contains("CHANGE_ME")) {
            return Optional.empty();
        }
        try {
            String userPrompt = (hint != null && !hint.isBlank())
                ? "Catégorie indiquée: " + hint.trim() + "\nDescription: " + description
                : "Description: " + description;
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", targetModel);
            body.put("temperature", 0.2);
            body.put("max_tokens", isNvidia ? 800 : 400);
            body.put("response_format", Map.of("type", "json_object"));
            if (isNvidia && targetModel != null && targetModel.toLowerCase(Locale.ROOT).contains("nemotron-3.5")) {
                body.put("chat_template_kwargs", Map.of("enable_thinking", false));
            }
            body.put("messages", List.of(
                Map.of("role", "system", "content", SYSTEM_PROMPT),
                Map.of("role", "user", "content", userPrompt)
            ));
            String payload = MAPPER.writeValueAsString(body);
            ApiResponse response = transport.postJson(targetBaseUrl + "/chat/completions", targetApiKey.trim(), payload);
            if (response == null || response.status() < 200 || response.status() >= 300 || response.body() == null) {
                LOGGER.warn("{} triage unavailable (status={}); failing over",
                    providerLabel, response == null ? -1 : response.status());
                return Optional.empty();
            }
            JsonNode root = MAPPER.readTree(response.body());
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            if (!content.isTextual() || content.asText().isBlank()) {
                return Optional.empty();
            }
            String rawContent = stripMarkdownJsonFence(content.asText());
            JsonNode parsed = MAPPER.readTree(rawContent);
            return parsed != null && parsed.isObject() ? Optional.of(parsed) : Optional.empty();
        } catch (Exception ex) {
            LOGGER.warn("{} triage failed ({}); failing over", providerLabel, ex.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    private static String stripMarkdownJsonFence(String content) {
        String trimmed = content == null ? "" : content.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1).trim();
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3).trim();
            }
        }
        return trimmed;
    }

    private static Optional<IncidentTriageSuggestion> parseAiResponse(JsonNode node, String provider) {
        String gravite = textOrNull(node, "gravite");
        String categorie = textOrNull(node, "categorie");
        String consignes = textOrNull(node, "consignesSecurite");
        String preDiag = textOrNull(node, "preDiagnostic");
        if (gravite == null || categorie == null || consignes == null || preDiag == null) {
            return Optional.empty();
        }
        String normGravite = gravite.toUpperCase(Locale.ROOT);
        if (!ALLOWED_GRAVITES.contains(normGravite)) {
            return Optional.empty();
        }
        String normCat = categorie.toUpperCase(Locale.ROOT);
        if (!ALLOWED_CATEGORIES.contains(normCat)) {
            normCat = "AUTRE";
        }
        boolean isGraveRm05 = !"NORMALE".equals(normGravite) || CATEGORIES_GRAVES_RM05.contains(normCat);
        String graviteRm05 = isGraveRm05 ? "GRAVE" : "NORMALE";
        String source = (provider != null && !provider.isBlank()) ? provider : "openai";
        return Optional.of(new IncidentTriageSuggestion(
            normGravite, graviteRm05, normCat, isGraveRm05, consignes, preDiag, source
        ));
    }

    static IncidentTriageSuggestion deterministicFallback(String description, String hint) {
        String lower = (description + " " + (hint == null ? "" : hint)).toLowerCase(Locale.ROOT);

        if (containsAny(lower, "gaz", "monoxyde", "odeur de gaz", "fuite_gaz")) {
            return new IncidentTriageSuggestion(
                "CRITIQUE",
                "GRAVE",
                "FUITE_GAZ",
                true,
                "Coupez immédiatement l'arrivée de gaz, ouvrez les fenêtres, n'actionnez aucun interrupteur ni flamme et évacuez le logement.",
                "Suspicion de fuite de gaz : intervention d'urgence requise avant toute remise en service.",
                "fallback"
            );
        }

        if (containsAny(lower, "étincelle", "etincelle", "court-circuit", "fumée", "fumee", "tableau électrique",
            "tableau electrique", "panne électrique", "panne electrique", "disjoncteur", "panne_elec",
            "électricité", "electricite", "odeur de brûlé", "odeur de brule", "compteur électrique", "compteur electrique", "compteur")) {
            boolean critical = containsAny(lower, "étincelle", "etincelle", "fumée", "fumee", "court-circuit", "odeur de brûlé", "odeur de brule", "brule");
            return new IncidentTriageSuggestion(
                critical ? "CRITIQUE" : "HAUTE",
                "GRAVE",
                "PANNE_ELEC",
                true,
                "Coupez le disjoncteur général si cela peut être fait sans danger et ne touchez aucun câble ou prise endommagée.",
                "Anomalie électrique nécessitant un contrôle de sécurité par un électricien habilité.",
                "fallback"
            );
        }

        if (containsAny(lower, "dégât des eaux", "degat des eaux", "inondation", "fuite d'eau", "fuite eau",
            "tuyau éclaté", "tuyau eclate", "plafond qui coule", "degat_eaux")) {
            return new IncidentTriageSuggestion(
                "HAUTE",
                "GRAVE",
                "DEGAT_EAUX",
                true,
                "Fermez le robinet d'arrêt général d'eau, coupez l'électricité dans la zone humide et protégez vos biens.",
                "Fuite d'eau active ou dégât des eaux : intervention plomberie prioritaire pour limiter l'extension.",
                "fallback"
            );
        }

        if (containsAny(lower, "chauffage", "chaudière", "chaudiere", "radiateur", "eau chaude")) {
            return new IncidentTriageSuggestion(
                "NORMALE",
                "NORMALE",
                "CHAUFFAGE",
                false,
                "Vérifiez la pression du circuit et évitez toute manipulation forcée de la chaudière.",
                "Dysfonctionnement du système de chauffage ou d'eau chaude sanitaire à diagnostiquer par un chauffagiste.",
                "fallback"
            );
        }

        if (containsAny(lower, "serrure", "porte bloquée", "porte bloquee", "clé cassée", "cle cassee", "serrurerie")) {
            return new IncidentTriageSuggestion(
                "NORMALE",
                "NORMALE",
                "SERRURERIE",
                false,
                "Ne forcez pas le cylindre afin d'éviter d'endommager le bâti de la porte.",
                "Incident de serrurerie nécessitant l'intervention d'un serrurier.",
                "fallback"
            );
        }

        if (containsAny(lower, "robinet", "évier", "evier", "lavabo", "wc", "toilettes", "siphon", "plomberie")) {
            return new IncidentTriageSuggestion(
                "NORMALE",
                "NORMALE",
                "PLOMBERIE",
                false,
                "Fermez le robinet d'arrêt local sous l'équipement concerné si un écoulement persiste.",
                "Anomalie de plomberie courante sans risque immédiat d'inondation majeure.",
                "fallback"
            );
        }

        return new IncidentTriageSuggestion(
            "NORMALE",
            "NORMALE",
            "AUTRE",
            false,
            "Sécurisez la zone si nécessaire et joignez des photos lors de la qualification par le gestionnaire.",
            "Incident courant à qualifier par le gestionnaire pour affectation technique.",
            "fallback"
        );
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String needle : needles) {
            if (haystack.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private static String textOrNull(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || !value.isTextual()) {
            return null;
        }
        String trimmed = value.asText().trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static final class HttpTransport implements Transport {
        private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

        @Override
        public ApiResponse postJson(String url, String apiKey, String jsonPayload) {
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonPayload, StandardCharsets.UTF_8))
                    .build();
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                return new ApiResponse(response.statusCode(), response.body());
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return new ApiResponse(0, null);
            } catch (Exception ex) {
                return new ApiResponse(0, null);
            }
        }
    }
}
