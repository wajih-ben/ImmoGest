package com.immogest.web.ai;

import com.immogest.core.dto.BienSearchRequest;
import com.immogest.core.dto.BienSearchResultDto;
import com.immogest.core.ejb.BienSearchService;
import com.immogest.web.ai.NaturalLanguageSearchAiService.ParsedSearchFilters;
import com.immogest.web.config.WebAppConfig;
import com.immogest.web.servlet.BienSearchServlet;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class NaturalLanguageSearchAiServiceTest {

    @Test
    void parsesFiltersViaOpenAiAndNormalizesInvertedBounds() {
        OpenAiClient client = new OpenAiClient(
                new WebAppConfig(Map.of("OPENAI_API_KEY", "sk-test-valid")::get),
                (url, key, payload) -> new OpenAiClient.ApiResponse(200, """
                        {"choices":[{"message":{"content":"{\\"ville\\":\\"Casablanca\\",\\"quartier\\":\\"Maarif\\",\\"codeType\\":\\"appartement\\",\\"surfaceMin\\":90,\\"surfaceMax\\":60,\\"loyerMin\\":3000,\\"loyerMax\\":5500}"}}]}
                        """)
        );
        NaturalLanguageSearchAiService service = new NaturalLanguageSearchAiService(client);

        ParsedSearchFilters filters = service.parse("Appartement Maarif Casablanca");
        assertEquals("openai", filters.source());
        assertEquals("Casablanca", filters.ville());
        assertEquals("Maarif", filters.quartier());
        assertEquals("APPARTEMENT", filters.codeType());
        assertEquals(new BigDecimal("60"), filters.surfaceMin());
        assertEquals(new BigDecimal("90"), filters.surfaceMax());
        assertEquals(new BigDecimal("3000"), filters.loyerMin());
        assertEquals(new BigDecimal("5500"), filters.loyerMax());
    }

    @Test
    void deterministicFallbackParsesFrenchNaturalLanguageQueries() {
        NaturalLanguageSearchAiService service = new NaturalLanguageSearchAiService(
                new OpenAiClient(new WebAppConfig(k -> null), (u, k, p) -> null)
        );

        ParsedSearchFilters f1 = service.parse("Appartement 3 pièces à Casablanca sous 5500 MAD");
        assertEquals("fallback", f1.source());
        assertEquals("Casablanca", f1.ville());
        assertEquals("APPARTEMENT", f1.codeType());
        assertEquals(new BigDecimal("5500"), f1.loyerMax());

        ParsedSearchFilters f2 = service.parse("Maison à Rabat Agdal entre 8000 et 12000 MAD plus de 140 m2");
        assertEquals("Rabat", f2.ville());
        assertEquals("Agdal", f2.quartier());
        assertEquals("MAISON", f2.codeType());
        assertEquals(new BigDecimal("8000"), f2.loyerMin());
        assertEquals(new BigDecimal("12000"), f2.loyerMax());
        assertEquals(new BigDecimal("140"), f2.surfaceMin());

        ParsedSearchFilters f3 = service.parse("Appartement entre 100 et 150 m2 pour enfant à Casablanca");
        assertEquals("Casablanca", f3.ville());
        assertNull(f3.quartier());
        assertEquals(new BigDecimal("100"), f3.surfaceMin());
        assertEquals(new BigDecimal("150"), f3.surfaceMax());
        assertNull(f3.loyerMin());
        assertNull(f3.loyerMax());

        ParsedSearchFilters f4 = service.parse("Appartement moins de 120 m2 à Rabat");
        assertEquals("Rabat", f4.ville());
        assertEquals(new BigDecimal("120"), f4.surfaceMax());
        assertNull(f4.loyerMax());

        ParsedSearchFilters empty = service.parse("   ");
        assertFalse(empty.hasAnyFilter());
    }

    @Test
    void bienSearchServletAppliesAiParsedFiltersAndAllowsExplicitOverride() throws Exception {
        BienSearchService searchService = mock(BienSearchService.class);
        when(searchService.searchAvailable(any()))
                .thenReturn(new BienSearchResultDto(List.of(), 0L, 0, 20));

        NaturalLanguageSearchAiService nlService = new NaturalLanguageSearchAiService(
                new OpenAiClient(new WebAppConfig(k -> null), (u, k, p) -> null)
        );
        BienSearchServlet servlet = new BienSearchServlet(searchService, nlService);

        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getMethod()).thenReturn("GET");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getParameter("q")).thenReturn("Appartement à Casablanca sous 5500 MAD");
        when(req.getParameter("quartier")).thenReturn("Gauthier");
        when(req.getRequestDispatcher(BienSearchServlet.VIEW_LIST)).thenReturn(dispatcher);

        servlet.service(req, res);

        ArgumentCaptor<BienSearchRequest> captor = ArgumentCaptor.forClass(BienSearchRequest.class);
        verify(searchService).searchAvailable(captor.capture());
        assertEquals("Casablanca", captor.getValue().ville());
        assertEquals("Gauthier", captor.getValue().quartier());
        assertEquals("APPARTEMENT", captor.getValue().typeCode());
        assertEquals(new BigDecimal("5500"), captor.getValue().loyerMax());
        verify(req).setAttribute("aiSource", "fallback");
        verify(dispatcher).forward(req, res);
    }

    @Test
    void switchesAutomaticallyToNvidiaWhenOpenAiFails() {
        OpenAiClient client = new OpenAiClient(
                new WebAppConfig(Map.of(
                        "OPENAI_API_KEY", "sk-test-valid",
                        "NVIDIA_API_KEY", "nvapi-test-valid"
                )::get),
                (url, key, payload) -> {
                    if (url.contains("api.openai.com")) {
                        throw new RuntimeException("OpenAI timeout");
                    }
                    return new OpenAiClient.ApiResponse(200, """
                            {"choices":[{"message":{"content":"{\\"ville\\":\\"Tanger\\",\\"quartier\\":\\"Malabata\\",\\"codeType\\":\\"VILLA\\",\\"surfaceMin\\":200,\\"surfaceMax\\":null,\\"loyerMin\\":null,\\"loyerMax\\":15000}"}}]}
                            """);
                }
        );
        NaturalLanguageSearchAiService service = new NaturalLanguageSearchAiService(client);
        ParsedSearchFilters filters = service.parse("Villa Malabata Tanger min 200 m2 max 15000 MAD");

        assertEquals("nvidia", filters.source());
        assertEquals("Tanger", filters.ville());
        assertEquals("Malabata", filters.quartier());
        assertEquals("VILLA", filters.codeType());
        assertEquals(new BigDecimal("200"), filters.surfaceMin());
        assertEquals(new BigDecimal("15000"), filters.loyerMax());
    }
}
