package com.immogest.web.ai;

import com.immogest.web.ai.PropertyListingAiService.ListingInput;
import com.immogest.web.ai.PropertyListingAiService.ListingSuggestion;
import com.immogest.web.config.WebAppConfig;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PropertyListingAiServiceTest {

    @Test
    void usesOpenAiSuggestionWhenAvailableAndValid() {
        OpenAiClient client = new OpenAiClient(
                new WebAppConfig(Map.of("OPENAI_API_KEY", "sk-test-valid")::get),
                (url, key, payload) -> new OpenAiClient.ApiResponse(200, """
                        {"choices":[{"message":{"content":"{\\"descriptionFr\\":\\"Bel appartement lumineux à Maarif.\\",\\"descriptionEn\\":\\"Bright apartment in Maarif.\\",\\"estimatedRentMad\\":6200,\\"rentMinMad\\":5800,\\"rentMaxMad\\":6600,\\"rationale\\":\\"Quartier prisé de Casablanca.\\"}"}}]}
                        """)
        );
        PropertyListingAiService service = new PropertyListingAiService(client);

        ListingSuggestion suggestion = service.suggest(new ListingInput(
                "APPARTEMENT", "Casablanca", "Maarif", "10 rue Jura",
                new BigDecimal("75"), 3, new BigDecimal("200"),
                3, true, true, null, false, null, false
        ));

        assertEquals("openai", suggestion.source());
        assertEquals(new BigDecimal("6200"), suggestion.estimatedRentMad());
        assertEquals(new BigDecimal("5800"), suggestion.rentMinMad());
        assertEquals(new BigDecimal("6600"), suggestion.rentMaxMad());
        assertTrue(suggestion.descriptionFr().contains("Maarif"));
        assertTrue(suggestion.descriptionEn().contains("Maarif"));
    }

    @Test
    void fallsBackDeterministicallyAcrossPropertyTypesWhenOpenAiUnavailable() {
        OpenAiClient unconfigured = new OpenAiClient(
                new WebAppConfig(k -> null),
                (u, k, p) -> new OpenAiClient.ApiResponse(503, null)
        );
        PropertyListingAiService service = new PropertyListingAiService(unconfigured);

        ListingSuggestion apt = service.suggest(new ListingInput(
                "APPARTEMENT", "Casablanca", "Gauthier", null,
                new BigDecimal("80"), 3, null, 2, true, true, null, false, null, false
        ));
        assertEquals("fallback", apt.source());
        assertTrue(apt.estimatedRentMad().compareTo(new BigDecimal("6000")) >= 0);
        assertTrue(apt.rentMinMad().compareTo(apt.estimatedRentMad()) <= 0);
        assertTrue(apt.rentMaxMad().compareTo(apt.estimatedRentMad()) >= 0);
        assertTrue(apt.descriptionFr().contains("Appartement"));
        assertTrue(apt.descriptionEn().contains("Apartment"));

        ListingSuggestion maison = service.suggest(new ListingInput(
                "MAISON", "Meknès", "Hamria", null,
                new BigDecimal("160"), 5, null, null, false, false, new BigDecimal("40"), true, null, false
        ));
        assertEquals("fallback", maison.source());
        assertTrue(maison.descriptionFr().contains("Maison"));
        assertTrue(maison.descriptionEn().contains("House"));

        ListingSuggestion local = service.suggest(new ListingInput(
                "LOCAL_COMMERCIAL", "Rabat", "Agdal", null,
                new BigDecimal("100"), 1, null, null, false, false, null, false, "Bureaux", true
        ));
        assertEquals("fallback", local.source());
        assertTrue(local.descriptionFr().contains("Local commercial"));
        assertTrue(local.descriptionEn().contains("Commercial space"));

        ListingSuggestion villa = service.suggest(new ListingInput(
                "VILLA", "Marrakech", "Guéliz", null,
                new BigDecimal("220"), 6, null, null, false, false, new BigDecimal("80"), true, null, false
        ));
        assertEquals("fallback", villa.source());
        assertTrue(villa.descriptionFr().contains("Maison"));
    }

    @Test
    void switchesAutomaticallyToNvidiaWhenOpenAiReturnsError() {
        OpenAiClient client = new OpenAiClient(
                new WebAppConfig(Map.of(
                        "OPENAI_API_KEY", "sk-test-valid",
                        "NVIDIA_API_KEY", "nvapi-test-valid"
                )::get),
                (url, key, payload) -> {
                    if (url.contains("api.openai.com")) {
                        return new OpenAiClient.ApiResponse(429, "rate limited");
                    }
                    return new OpenAiClient.ApiResponse(200, """
                            {"choices":[{"message":{"content":"{\\"descriptionFr\\":\\"Appartement moderne à Agdal.\\",\\"descriptionEn\\":\\"Modern apartment in Agdal.\\",\\"estimatedRentMad\\":7500,\\"rentMinMad\\":7000,\\"rentMaxMad\\":8000,\\"rationale\\":\\"Quartier Agdal à Rabat.\\"}"}}]}
                            """);
                }
        );
        PropertyListingAiService service = new PropertyListingAiService(client);
        ListingSuggestion suggestion = service.suggest(new ListingInput(
                "APPARTEMENT", "Rabat", "Agdal", null,
                new BigDecimal("90"), 3, null, 2, true, false, null, false, null, false
        ));

        assertEquals("nvidia", suggestion.source());
        assertEquals(new BigDecimal("7500"), suggestion.estimatedRentMad());
        assertTrue(suggestion.descriptionFr().contains("Agdal"));
    }

    @Test
    void switchesToNvidiaWhenOpenAiReturnsIncompleteDomainJson() {
        OpenAiClient client = new OpenAiClient(
                new WebAppConfig(Map.of(
                        "OPENAI_API_KEY", "sk-test-valid",
                        "NVIDIA_API_KEY", "nvapi-test-valid"
                )::get),
                (url, key, payload) -> {
                    if (url.contains("api.openai.com")) {
                        return new OpenAiClient.ApiResponse(200, """
                                {"choices":[{"message":{"content":"{\\"descriptionFr\\":\\"Incomplet\\"}"}}]}
                                """);
                    }
                    return new OpenAiClient.ApiResponse(200, """
                            {"choices":[{"message":{"content":"{\\"descriptionFr\\":\\"Appartement à Tanger.\\",\\"descriptionEn\\":\\"Apartment in Tangier.\\",\\"estimatedRentMad\\":6800}"}}]}
                            """);
                }
        );
        PropertyListingAiService service = new PropertyListingAiService(client);
        ListingSuggestion suggestion = service.suggest(new ListingInput(
                "APPARTEMENT", "Tanger", "Malabata", null,
                new BigDecimal("85"), 3, null, 4, true, true, null, false, null, false
        ));

        assertEquals("nvidia", suggestion.source());
        assertEquals(new BigDecimal("6800"), suggestion.estimatedRentMad());
        assertTrue(suggestion.rationale().contains("NVIDIA"));
    }
}
