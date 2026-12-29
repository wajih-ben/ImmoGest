package com.immogest.web.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.immogest.web.config.WebAppConfig;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Server-side OpenAI Chat Completions client (JSON object mode).
 * Reads OPENAI_API_KEY exclusively via WebAppConfig on the server, never logs secrets,
 * and returns Optional.empty() when unconfigured or unreachable so callers can fall back cleanly.
 */
public class OpenAiClient {

    public record ApiResponse(int status, String body) {
    }

    @FunctionalInterface
    public interface Transport {
        ApiResponse postJson(String url, String apiKey, String jsonPayload);
    }

    private static final Logger LOGGER = Logger.getLogger(OpenAiClient.class.getName());
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final WebAppConfig config;
    private final Transport transport;

    public OpenAiClient() {
        this(new WebAppConfig(), new HttpTransport());
    }

    public OpenAiClient(WebAppConfig config, Transport transport) {
        this.config = config;
        this.transport = transport;
    }

    public boolean isConfigured() {
        return config.isOpenAiConfigured();
    }

    /**
     * Calls OpenAI Chat Completions with JSON mode and returns the parsed JSON object from
     * choices[0].message.content, or Optional.empty() if unconfigured or on any failure.
     */
    public Optional<JsonNode> chatJson(String systemPrompt, String userPrompt) {
        String apiKey = config.openAiApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            return Optional.empty();
        }
        try {
            Map<String, Object> body = Map.of(
                    "model", config.openAiModel(),
                    "temperature", 0.3,
                    "max_tokens", 600,
                    "response_format", Map.of("type", "json_object"),
                    "messages", List.of(
                            Map.of("role", "system", "content", systemPrompt),
                            Map.of("role", "user", "content", userPrompt)
                    )
            );
            String payload = MAPPER.writeValueAsString(body);
            String endpoint = config.openAiBaseUrl() + "/chat/completions";
            ApiResponse response = transport.postJson(endpoint, apiKey, payload);
            if (response == null || response.status() < 200 || response.status() >= 300 || response.body() == null) {
                LOGGER.log(Level.WARNING, "OpenAI request unavailable (status={0}); using fallback",
                        response == null ? -1 : response.status());
                return Optional.empty();
            }
            JsonNode root = MAPPER.readTree(response.body());
            JsonNode contentNode = root.path("choices").path(0).path("message").path("content");
            if (contentNode.isMissingNode() || !contentNode.isTextual() || contentNode.asText().isBlank()) {
                LOGGER.warning("OpenAI response missing choices[0].message.content; using fallback");
                return Optional.empty();
            }
            JsonNode parsed = MAPPER.readTree(contentNode.asText());
            return parsed != null && parsed.isObject() ? Optional.of(parsed) : Optional.empty();
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "OpenAI call failed ({0}); using fallback", ex.getClass().getSimpleName());
            return Optional.empty();
        }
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
