package com.immogest.web.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.immogest.web.config.WebAppConfig;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class OpenAiClientTest {

    @Test
    void returnsEmptyWhenKeyMissingOrPlaceholder() {
        OpenAiClient unconfigured = new OpenAiClient(
                new WebAppConfig(key -> null),
                (url, apiKey, payload) -> fail("Transport should not be called without key")
        );
        assertFalse(unconfigured.isConfigured());
        assertTrue(unconfigured.chatJson("sys", "user").isEmpty());

        OpenAiClient placeholder = new OpenAiClient(
                new WebAppConfig(Map.of("OPENAI_API_KEY", "sk-proj-CHANGE_ME")::get),
                (url, apiKey, payload) -> fail("Transport should not be called with placeholder")
        );
        assertFalse(placeholder.isConfigured());
        assertTrue(placeholder.chatJson("sys", "user").isEmpty());
    }

    @Test
    void parsesValidJsonObjectFromChatCompletions() {
        AtomicReference<String> capturedUrl = new AtomicReference<>();
        AtomicReference<String> capturedKey = new AtomicReference<>();

        OpenAiClient client = new OpenAiClient(
                new WebAppConfig(Map.of(
                        "OPENAI_API_KEY", "sk-test-real-key",
                        "OPENAI_BASE_URL", "https://api.openai.com/v1/",
                        "OPENAI_MODEL", "gpt-4o-mini"
                )::get),
                (url, apiKey, payload) -> {
                    capturedUrl.set(url);
                    capturedKey.set(apiKey);
                    return new OpenAiClient.ApiResponse(200, """
                            {"choices":[{"message":{"content":"{\\"ville\\":\\"Casablanca\\",\\"loyerMax\\":5500}"}}]}
                            """);
                }
        );

        assertTrue(client.isConfigured());
        Optional<JsonNode> result = client.chatJson("system", "user");
        assertTrue(result.isPresent());
        assertEquals("Casablanca", result.get().get("ville").asText());
        assertEquals(5500, result.get().get("loyerMax").asInt());
        assertEquals("https://api.openai.com/v1/chat/completions", capturedUrl.get());
        assertEquals("sk-test-real-key", capturedKey.get());
    }

    @Test
    void returnsEmptyOnHttpErrorOrMalformedJsonOrTransportException() {
        WebAppConfig cfg = new WebAppConfig(Map.of("OPENAI_API_KEY", "sk-test-real")::get);

        OpenAiClient http500 = new OpenAiClient(cfg, (u, k, p) -> new OpenAiClient.ApiResponse(500, "err"));
        assertTrue(http500.chatJson("s", "u").isEmpty());

        OpenAiClient badContent = new OpenAiClient(cfg, (u, k, p) ->
                new OpenAiClient.ApiResponse(200, "{\"choices\":[{\"message\":{\"content\":\"not-json\"}}]}"));
        assertTrue(badContent.chatJson("s", "u").isEmpty());

        OpenAiClient throwsEx = new OpenAiClient(cfg, (u, k, p) -> {
            throw new IllegalStateException("network down");
        });
        assertTrue(throwsEx.chatJson("s", "u").isEmpty());
    }
}
