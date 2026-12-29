package com.immogest.ms.incidentservice.service;

import com.immogest.ms.incidentservice.dto.IncidentTriageRequest;
import com.immogest.ms.incidentservice.dto.IncidentTriageSuggestion;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IncidentTriageAiServiceTest {

    @Test
    void usesOpenAiWhenAvailable() {
        IncidentTriageAiService service = new IncidentTriageAiService(
            "sk-openai",
            "https://api.openai.com/v1",
            "gpt-4o-mini",
            "nvapi-nvidia",
            "https://integrate.api.nvidia.com/v1",
            "nvidia/nemotron-3.5-lightning-30b-a3b",
            (url, apiKey, payload) -> {
                assertEquals("https://api.openai.com/v1/chat/completions", url);
                assertEquals("sk-openai", apiKey);
                return new IncidentTriageAiService.ApiResponse(200, """
                    {"choices":[{"message":{"content":"{\\"gravite\\":\\"HAUTE\\",\\"categorie\\":\\"DEGAT_EAUX\\",\\"consignesSecurite\\":\\"Coupez l'eau.\\",\\"preDiagnostic\\":\\"Fuite importante.\\"}"}}]}
                    """);
            }
        );

        IncidentTriageSuggestion result = service.analyze(new IncidentTriageRequest("Fuite sous l'évier", null));
        assertEquals("openai", result.source());
        assertEquals("HAUTE", result.gravite());
        assertEquals("GRAVE", result.graviteRm05());
        assertEquals("DEGAT_EAUX", result.categorie());
        assertTrue(result.rm05AlerteGrave());
    }

    @Test
    void switchesAutomaticallyToNvidiaWhenOpenAiFails() {
        IncidentTriageAiService service = new IncidentTriageAiService(
            "sk-openai",
            "https://api.openai.com/v1",
            "gpt-4o-mini",
            "nvapi-nvidia",
            "https://integrate.api.nvidia.com/v1",
            "nvidia/nemotron-3.5-lightning-30b-a3b",
            (url, apiKey, payload) -> {
                if (url.contains("api.openai.com")) {
                    return new IncidentTriageAiService.ApiResponse(503, "OpenAI unavailable");
                }
                assertEquals("https://integrate.api.nvidia.com/v1/chat/completions", url);
                assertEquals("nvapi-nvidia", apiKey);
                assertTrue(payload.contains("\"enable_thinking\":false"));
                return new IncidentTriageAiService.ApiResponse(200, """
                    {"choices":[{"message":{"content":"```json\\n{\\"gravite\\":\\"CRITIQUE\\",\\"categorie\\":\\"FUITE_GAZ\\",\\"consignesSecurite\\":\\"Ouvrez les fenêtres et évacuez.\\",\\"preDiagnostic\\":\\"Suspicion de fuite de gaz.\\"}\\n```"}}]}
                    """);
            }
        );

        IncidentTriageSuggestion result = service.analyze(new IncidentTriageRequest("Forte odeur de gaz dans la cuisine", null));
        assertEquals("nvidia", result.source());
        assertEquals("CRITIQUE", result.gravite());
        assertEquals("GRAVE", result.graviteRm05());
        assertEquals("FUITE_GAZ", result.categorie());
        assertTrue(result.rm05AlerteGrave());
    }

    @Test
    void fallsBackDeterministicallyWhenBothProvidersFail() {
        IncidentTriageAiService service = new IncidentTriageAiService(
            "sk-openai",
            "https://api.openai.com/v1",
            "gpt-4o-mini",
            "nvapi-nvidia",
            "https://integrate.api.nvidia.com/v1",
            "nvidia/nemotron-3.5-lightning-30b-a3b",
            (url, apiKey, payload) -> new IncidentTriageAiService.ApiResponse(500, "down")
        );

        IncidentTriageSuggestion gas = service.analyze(new IncidentTriageRequest("Odeur de gaz", null));
        assertEquals("fallback", gas.source());
        assertEquals("CRITIQUE", gas.gravite());
        assertEquals("FUITE_GAZ", gas.categorie());
        assertTrue(gas.rm05AlerteGrave());

        IncidentTriageSuggestion other = service.analyze(new IncidentTriageRequest("Peinture écaillée dans le couloir", null));
        assertEquals("fallback", other.source());
        assertEquals("NORMALE", other.gravite());
        assertEquals("AUTRE", other.categorie());
        assertFalse(other.rm05AlerteGrave());
    }
}
