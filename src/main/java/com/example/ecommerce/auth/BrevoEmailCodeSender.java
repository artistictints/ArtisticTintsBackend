package com.example.ecommerce.auth;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Sends the registration code through Brevo's HTTPS transactional email API.
 *
 * <p>Render's free web services block outbound SMTP ports, so an HTTPS API is
 * used instead of connecting to Gmail's SMTP server. The sender address is a
 * normal mailbox (for example a Gmail address verified in Brevo), and only the
 * API key is secret. The code is never logged or returned by the application.</p>
 */
@Component
public class BrevoEmailCodeSender implements EmailCodeSender {
    private static final URI BREVO_EMAIL = URI.create("https://api.brevo.com/v3/smtp/email");
    private static final String GENERIC_FAILURE =
            "We could not send the verification email. Please try again later.";

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final String apiKey;
    private final String fromAddress;
    private final String fromName;

    public BrevoEmailCodeSender(
            @Value("${app.email.brevo-api-key:}") String apiKey,
            @Value("${app.email.from-address:}") String fromAddress,
            @Value("${app.email.from-name:Artistic Tints}") String fromName) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.fromAddress = fromAddress == null ? "" : fromAddress.trim();
        this.fromName = fromName == null ? "" : fromName.trim();
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    @Override
    public boolean isConfigured() {
        return !apiKey.isBlank() && !fromAddress.isBlank();
    }

    @Override
    public void send(String emailAddress, String subject, String message) {
        if (!isConfigured()) {
            throw new EmailDeliveryException(
                    "Email verification is not configured yet. Please contact support.");
        }

        String payload;
        try {
            payload = objectMapper.writeValueAsString(Map.of(
                    "sender", Map.of("name", fromName, "email", fromAddress),
                    "to", List.of(Map.of("email", emailAddress)),
                    "subject", subject,
                    "textContent", message,
                    "htmlContent", "<p>" + escapeHtml(message) + "</p>"));
        } catch (JsonProcessingException exception) {
            throw new EmailDeliveryException(GENERIC_FAILURE);
        }

        HttpRequest request = HttpRequest.newBuilder()
                .uri(BREVO_EMAIL)
                .timeout(Duration.ofSeconds(15))
                .header("api-key", apiKey)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            if (status < 200 || status >= 300) {
                throw new EmailDeliveryException(GENERIC_FAILURE);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new EmailDeliveryException(GENERIC_FAILURE);
        } catch (IOException exception) {
            throw new EmailDeliveryException(GENERIC_FAILURE);
        }
    }

    private static String escapeHtml(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
