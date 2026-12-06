package com.example.ecommerce.auth;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Sends the registration code through Twilio's HTTPS Messages API.
 *
 * <p>No Twilio SDK is required. Credentials come from environment variables so
 * nothing secret is committed. The code is sent to the user's phone and is
 * never logged or returned by the application.</p>
 */
@Component
public class TwilioSmsSender implements SmsSender {
    private static final URI TWILIO_MESSAGES = URI.create("https://api.twilio.com/2010-04-01/Accounts/");
    private static final String GENERIC_FAILURE =
            "We could not send the verification code by SMS. Please try again later.";

    private final HttpClient httpClient;
    private final String accountSid;
    private final String authToken;
    private final String fromNumber;
    private final String messagingServiceSid;

    public TwilioSmsSender(
            @Value("${app.sms.account-sid:}") String accountSid,
            @Value("${app.sms.auth-token:}") String authToken,
            @Value("${app.sms.from-number:}") String fromNumber,
            @Value("${app.sms.messaging-service-sid:}") String messagingServiceSid) {
        this.accountSid = accountSid == null ? "" : accountSid.trim();
        this.authToken = authToken == null ? "" : authToken.trim();
        this.fromNumber = fromNumber == null ? "" : fromNumber.trim();
        this.messagingServiceSid = messagingServiceSid == null ? "" : messagingServiceSid.trim();
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    @Override
    public boolean isConfigured() {
        return !accountSid.isBlank() && !authToken.isBlank()
                && !(fromNumber.isBlank() && messagingServiceSid.isBlank());
    }

    @Override
    public void send(String phoneNumber, String message) {
        if (!isConfigured()) {
            throw new SmsDeliveryException(
                    "SMS verification is not configured yet. Please contact support.");
        }

        StringBuilder form = new StringBuilder()
                .append("To=").append(encode(phoneNumber))
                .append("&Body=").append(encode(message));
        if (fromNumber.isBlank()) {
            form.append("&MessagingServiceSid=").append(encode(messagingServiceSid));
        } else {
            form.append("&From=").append(encode(fromNumber));
        }

        String credentials = accountSid + ":" + authToken;
        HttpRequest request = HttpRequest.newBuilder()
                .uri(TWILIO_MESSAGES.resolve(encodePath(accountSid) + "/Messages.json"))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Basic " + Base64.getEncoder()
                        .encodeToString(credentials.getBytes(StandardCharsets.UTF_8)))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form.toString(), StandardCharsets.UTF_8))
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            if (status < 200 || status >= 300) {
                throw new SmsDeliveryException(GENERIC_FAILURE);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new SmsDeliveryException(GENERIC_FAILURE);
        } catch (IOException exception) {
            throw new SmsDeliveryException(GENERIC_FAILURE);
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String encodePath(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
