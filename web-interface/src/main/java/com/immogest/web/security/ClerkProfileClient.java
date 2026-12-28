package com.immogest.web.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.immogest.web.config.WebAppConfig;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;

/** Retrieves identity only from the authenticated Clerk Backend API, never browser fields. */
public class ClerkProfileClient {
    public record Profile(String subject, String email, String firstName, String lastName) {}
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private static final ObjectMapper JSON = new ObjectMapper();

    public Profile fetch(String subject) {
        String secret = new WebAppConfig().clerkSecretKey();
        if (secret == null || subject == null || !subject.matches("user_[A-Za-z0-9]{1,95}")) {
            throw new ProfileUnavailableException();
        }
        HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.clerk.com/v1/users/" + subject))
                .header("Authorization", "Bearer " + secret).timeout(Duration.ofSeconds(5)).GET().build();
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
                int status = response.statusCode();
                if (status == 200) {
                    return parse(subject, JSON.readTree(response.body()));
                }
                if (attempt == 0 && (status >= 500 || status == 429)) {
                    continue;
                }
                throw new ProfileUnavailableException();
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new ProfileUnavailableException();
            } catch (java.io.IOException ex) {
                if (attempt == 0) {
                    continue;
                }
                throw new ProfileUnavailableException();
            }
        }
        throw new ProfileUnavailableException();
    }

    static Profile parse(String subject, JsonNode data) {
        if (!subject.equals(data.path("id").asText()) || data.path("banned").asBoolean()
                || data.path("locked").asBoolean()) throw new SecurityException("Account unavailable");
        String primaryId = data.path("primary_email_address_id").asText();
        for (JsonNode email : data.path("email_addresses")) {
            if (primaryId.equals(email.path("id").asText())
                    && "verified".equals(email.path("verification").path("status").asText())) {
                String address = email.path("email_address").asText().trim();
                if (address.isBlank() || address.length() > 150 || !address.contains("@")) break;
                String firstName = data.path("first_name").asText("").trim();
                String lastName = data.path("last_name").asText("").trim();
                if (firstName.isBlank() && lastName.isBlank()) {
                    String username = data.path("username").asText("").trim();
                    firstName = !username.isBlank() ? username : address.substring(0, address.indexOf('@'));
                }
                return new Profile(subject, address, firstName, lastName);
            }
        }
        throw new ProfileUnavailableException();
    }

    public static class ProfileUnavailableException extends RuntimeException {
        public ProfileUnavailableException() { super("Account profile temporarily unavailable"); }
    }
}
