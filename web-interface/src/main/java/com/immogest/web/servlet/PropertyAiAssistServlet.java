package com.immogest.web.servlet;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.immogest.web.ai.PropertyListingAiService;
import com.immogest.web.ai.PropertyListingAiService.ListingInput;
import com.immogest.web.ai.PropertyListingAiService.ListingSuggestion;
import com.immogest.web.support.FormInputs;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Server-side AI listing description (FR/EN) and rent estimation (MAD) endpoint for GESTIONNAIRE.
 * Route: POST /gestion/biens/ai-assist (protected by RoleAuthorizationFilter + CsrfFilter).
 */
@WebServlet("/gestion/biens/ai-assist")
public class PropertyAiAssistServlet extends HttpServlet {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private final PropertyListingAiService aiService;

    public PropertyAiAssistServlet() {
        this(new PropertyListingAiService());
    }

    public PropertyAiAssistServlet(PropertyListingAiService aiService) {
        this.aiService = aiService;
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        ListingInput input;
        try {
            input = parseInput(request);
        } catch (IllegalArgumentException ex) {
            writeJson(response, HttpServletResponse.SC_BAD_REQUEST,
                    Map.of("error", ex.getMessage() == null ? "Invalid input" : ex.getMessage()));
            return;
        }

        ListingSuggestion suggestion = aiService.suggest(input);
        writeJson(response, HttpServletResponse.SC_OK, suggestion);
    }

    private static ListingInput parseInput(HttpServletRequest request) throws IOException {
        String contentType = request.getContentType();
        if (contentType != null && contentType.toLowerCase().contains("application/json")) {
            byte[] raw = request.getInputStream().readAllBytes();
            if (raw.length == 0) {
                throw new IllegalArgumentException("Empty JSON body");
            }
            JsonNode node;
            try {
                node = MAPPER.readTree(new String(raw, StandardCharsets.UTF_8));
            } catch (Exception ex) {
                throw new IllegalArgumentException("Malformed JSON body");
            }
            if (node == null || !node.isObject()) {
                throw new IllegalArgumentException("JSON object expected");
            }
            return new ListingInput(
                    textNode(node, "type"),
                    textNode(node, "ville"),
                    textNode(node, "quartier"),
                    textNode(node, "rue"),
                    decimalNode(node, "surface", false),
                    intNode(node, "nbPieces", 1, 500),
                    decimalNode(node, "charges", true),
                    intNode(node, "etage", -5, 200),
                    boolNode(node, "ascenseur"),
                    boolNode(node, "balcon"),
                    decimalNode(node, "surfaceJardin", true),
                    boolNode(node, "garage"),
                    textNode(node, "activiteAutorisee"),
                    boolNode(node, "vitrine")
            );
        }

        return new ListingInput(
                FormInputs.trimToNull(request.getParameter("type")),
                FormInputs.trimToNull(request.getParameter("ville")),
                FormInputs.trimToNull(request.getParameter("quartier")),
                FormInputs.trimToNull(request.getParameter("rue")),
                parseDecimalParam(request.getParameter("surface"), "surface", false),
                parseIntParam(request.getParameter("nbPieces"), "nbPieces", 1, 500),
                parseDecimalParam(request.getParameter("charges"), "charges", true),
                parseIntParam(request.getParameter("etage"), "etage", -5, 200),
                "true".equalsIgnoreCase(request.getParameter("ascenseur")),
                "true".equalsIgnoreCase(request.getParameter("balcon")),
                parseDecimalParam(request.getParameter("surfaceJardin"), "surfaceJardin", true),
                "true".equalsIgnoreCase(request.getParameter("garage")),
                FormInputs.trimToNull(request.getParameter("activiteAutorisee")),
                "true".equalsIgnoreCase(request.getParameter("vitrine"))
        );
    }

    private static String textNode(JsonNode node, String field) {
        JsonNode child = node.get(field);
        if (child == null || child.isNull()) {
            return null;
        }
        return FormInputs.trimToNull(child.asText());
    }

    private static BigDecimal decimalNode(JsonNode node, String field, boolean allowZero) {
        JsonNode child = node.get(field);
        if (child == null || child.isNull()) {
            return null;
        }
        return parseDecimalParam(child.asText(), field, allowZero);
    }

    private static Integer intNode(JsonNode node, String field, int min, int max) {
        JsonNode child = node.get(field);
        if (child == null || child.isNull()) {
            return null;
        }
        return parseIntParam(child.asText(), field, min, max);
    }

    private static boolean boolNode(JsonNode node, String field) {
        JsonNode child = node.get(field);
        return child != null && (child.asBoolean(false) || "true".equalsIgnoreCase(child.asText()));
    }

    private static BigDecimal parseDecimalParam(String raw, String field, boolean allowZero) {
        String trimmed = FormInputs.trimToNull(raw);
        if (trimmed == null) {
            return null;
        }
        String normalized = trimmed.indexOf('.') < 0 ? trimmed.replace(',', '.') : trimmed;
        try {
            BigDecimal value = new BigDecimal(normalized);
            if (allowZero ? value.signum() < 0 : value.signum() <= 0) {
                throw new IllegalArgumentException("Invalid " + field);
            }
            return value;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid " + field);
        }
    }

    private static Integer parseIntParam(String raw, String field, int min, int max) {
        String trimmed = FormInputs.trimToNull(raw);
        if (trimmed == null) {
            return null;
        }
        try {
            int value = Integer.parseInt(trimmed);
            if (value < min || value > max) {
                throw new IllegalArgumentException("Invalid " + field);
            }
            return value;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid " + field);
        }
    }

    private static void writeJson(HttpServletResponse response, int status, Object payload) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json; charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        MAPPER.writeValue(response.getWriter(), payload);
    }
}
