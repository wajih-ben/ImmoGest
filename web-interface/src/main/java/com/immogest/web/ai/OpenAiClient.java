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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Server-side AI Chat Completions client (JSON object mode) with automatic failover:
 * OpenAI (primary) -> NVIDIA NIM (secondary) -> Optional.empty() (deterministic fallback).
 * Reads API keys exclusively via WebAppConfig on the server and never logs secrets.
 */
public class OpenAiClient {

    public record ApiResponse(int status, String body) {
    }

    public record ChatJsonResult(JsonNode json, String provider) {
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

    public boolean isNvidiaConfigured() {
        return config.isNvidiaConfigured();
    }

    public boolean isAnyAiConfigured() {
        return isConfigured() || isNvidiaConfigured();
    }

    /**
     * Calls OpenAI Chat Completions with automatic failover to NVIDIA NIM, returning only the JSON node.
     */
    public Optional<JsonNode> chatJson(String systemPrompt, String userPrompt) {
        return chatJsonWithProvider(systemPrompt, userPrompt).map(ChatJsonResult::json);
    }

    /**
     * Calls OpenAI Chat Completions (primary) and automatically switches to NVIDIA NIM (secondary)
     * if OpenAI is unconfigured, returns an HTTP error, times out, or returns malformed JSON.
     */
    public Optional<ChatJsonResult> chatJsonWithProvider(String systemPrompt, String userPrompt) {
        return chatWithFailover(systemPrompt, userPrompt,
                (json, provider) -> Optional.of(new ChatJsonResult(json, provider)));
    }

    /**
     * Calls OpenAI Chat Completions (primary) and automatically switches to NVIDIA NIM (secondary)
     * if OpenAI is unconfigured, returns an HTTP error, times out, returns malformed JSON,
     * or fails domain validation in {@code mapper}.
     */
    public <T> Optional<T> chatWithFailover(
            String systemPrompt,
            String userPrompt,
            BiFunction<JsonNode, String, Optional<T>> mapper
    ) {
        Objects.requireNonNull(mapper, "mapper");
        String openAiKey = config.openAiApiKey();
        if (openAiKey != null && !openAiKey.isBlank()) {
            Optional<JsonNode> openAiResult = invokeChatCompletions(
                    "OpenAI",
                    config.openAiBaseUrl() + "/chat/completions",
                    openAiKey,
                    config.openAiModel(),
                    systemPrompt,
                    userPrompt,
                    false
            );
            if (openAiResult.isPresent()) {
                Optional<T> mapped = mapper.apply(openAiResult.get(), "openai");
                if (mapped.isPresent()) {
                    return mapped;
                }
                LOGGER.log(Level.WARNING, "OpenAI response failed domain validation; failing over");
            }
        }

        String nvidiaKey = config.nvidiaApiKey();
        if (nvidiaKey != null && !nvidiaKey.isBlank()) {
            Optional<JsonNode> nvidiaResult = invokeChatCompletions(
                    "NVIDIA",
                    config.nvidiaBaseUrl() + "/chat/completions",
                    nvidiaKey,
                    config.nvidiaModel(),
                    systemPrompt,
                    userPrompt,
                    true
            );
            if (nvidiaResult.isPresent()) {
                Optional<T> mapped = mapper.apply(nvidiaResult.get(), "nvidia");
                if (mapped.isPresent()) {
                    return mapped;
                }
                LOGGER.log(Level.WARNING, "NVIDIA response failed domain validation; failing over");
            }
        }

        return Optional.empty();
    }

    private Optional<JsonNode> invokeChatCompletions(
            String providerLabel,
            String endpoint,
            String apiKey,
            String model,
            String systemPrompt,
            String userPrompt,
            boolean isNvidia
    ) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", model);
            body.put("temperature", 0.3);
            body.put("max_tokens", isNvidia ? 900 : 600);
            body.put("response_format", Map.of("type", "json_object"));
            if (isNvidia && model != null && model.toLowerCase(Locale.ROOT).contains("nemotron-3.5")) {
                body.put("chat_template_kwargs", Map.of("enable_thinking", false));
            }
            body.put("messages", List.of(
                    Map.of("role", "system", "content", systemPrompt),
                    Map.of("role", "user", "content", userPrompt)
            ));

            String payload = MAPPER.writeValueAsString(body);
            ApiResponse response = transport.postJson(endpoint, apiKey, payload);
            if (response == null || response.status() < 200 || response.status() >= 300 || response.body() == null) {
                LOGGER.log(Level.WARNING, "{0} request unavailable (status={1}); failing over",
                        new Object[]{providerLabel, response == null ? -1 : response.status()});
                return Optional.empty();
            }
            JsonNode root = MAPPER.readTree(response.body());
            JsonNode contentNode = root.path("choices").path(0).path("message").path("content");
            if (contentNode.isMissingNode() || !contentNode.isTextual() || contentNode.asText().isBlank()) {
                LOGGER.log(Level.WARNING, "{0} response missing choices[0].message.content; failing over", providerLabel);
                return Optional.empty();
            }
            String rawContent = stripMarkdownJsonFence(contentNode.asText());
            JsonNode parsed = MAPPER.readTree(rawContent);
            return parsed != null && parsed.isObject() ? Optional.of(parsed) : Optional.empty();
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "{0} call failed ({1}); failing over",
                    new Object[]{providerLabel, ex.getClass().getSimpleName()});
            return Optional.empty();
        }
    }

    static String stripMarkdownJsonFence(String content) {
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
