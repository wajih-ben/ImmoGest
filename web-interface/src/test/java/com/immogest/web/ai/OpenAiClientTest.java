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

    @Test
    void failsOverToNvidiaWhenOpenAiFailsOrReturnsInvalidJson() {
        WebAppConfig cfg = new WebAppConfig(Map.of(
                "OPENAI_API_KEY", "sk-test-real",
                "NVIDIA_API_KEY", "nvapi-test-real"
        )::get);

        AtomicReference<String> nvidiaPayload = new AtomicReference<>();
        OpenAiClient client = new OpenAiClient(cfg, (url, key, payload) -> {
            if (url.contains("api.openai.com")) {
                return new OpenAiClient.ApiResponse(503, "openai down");
            }
            nvidiaPayload.set(payload);
            assertEquals("https://integrate.api.nvidia.com/v1/chat/completions", url);
            assertEquals("nvapi-test-real", key);
            return new OpenAiClient.ApiResponse(200, """
                    {"choices":[{"message":{"content":"```json\\n{\\"ville\\":\\"Rabat\\",\\"loyerMax\\":7000}\\n```"}}]}
                    """);
        });

        assertTrue(client.isConfigured());
        assertTrue(client.isNvidiaConfigured());
        assertTrue(client.isAnyAiConfigured());

        Optional<OpenAiClient.ChatJsonResult> result = client.chatJsonWithProvider("sys", "user");
        assertTrue(result.isPresent());
        assertEquals("nvidia", result.get().provider());
        assertEquals("Rabat", result.get().json().get("ville").asText());
        assertEquals(7000, result.get().json().get("loyerMax").asInt());
        assertTrue(nvidiaPayload.get().contains("\"enable_thinking\":false"));
    }

    @Test
    void usesNvidiaDirectlyWhenOpenAiUnconfiguredAndReturnsEmptyWhenBothFail() {
        WebAppConfig onlyNvidia = new WebAppConfig(Map.of("NVIDIA_API_KEY", "nvapi-only")::get);
        OpenAiClient client = new OpenAiClient(onlyNvidia, (url, key, payload) -> {
            assertTrue(url.contains("integrate.api.nvidia.com"));
            return new OpenAiClient.ApiResponse(200, """
                    {"choices":[{"message":{"content":"{\\"ok\\":true}"}}]}
                    """);
        });
        Optional<OpenAiClient.ChatJsonResult> res = client.chatJsonWithProvider("s", "u");
        assertTrue(res.isPresent());
        assertEquals("nvidia", res.get().provider());
        assertTrue(res.get().json().get("ok").asBoolean());

        WebAppConfig bothCfg = new WebAppConfig(Map.of(
                "OPENAI_API_KEY", "sk-test",
                "NVIDIA_API_KEY", "nvapi-test"
        )::get);
        OpenAiClient bothFail = new OpenAiClient(bothCfg, (url, key, payload) ->
                new OpenAiClient.ApiResponse(500, "down"));
        assertTrue(bothFail.chatJsonWithProvider("s", "u").isEmpty());
    }
}
