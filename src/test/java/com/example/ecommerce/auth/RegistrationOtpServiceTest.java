package com.example.ecommerce.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.ecommerce.dto.RegistrationInitiationResponse;
import com.example.ecommerce.dto.UserRegistrationRequest;
import com.example.ecommerce.dto.UserRegistrationVerifyRequest;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.service.UserService;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class RegistrationOtpServiceTest {
    private static final Pattern CODE_PATTERN = Pattern.compile("\\b(\\d{6})\\b");
    private static final String PASSWORD = "secret12";

    private final UserService userService = mock(UserService.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final CapturingSmsSender smsSender = new CapturingSmsSender();
    private final CapturingEmailSender emailSender = new CapturingEmailSender(false);
    private final RegistrationOtpService service =
            new RegistrationOtpService(userService, passwordEncoder, new RateLimiter(), smsSender, emailSender);

    @Test
    void startSendsTheCodeToTheUsersPhoneButNeverReturnsIt() {
        when(passwordEncoder.encode(PASSWORD)).thenReturn("encoded-secret");

        RegistrationInitiationResponse response = service.start(
                new UserRegistrationRequest(
                        "newuser", "new@example.com", "+91 98765 43210", PASSWORD),
                "127.0.0.1");

        assertEquals("+91****3210", response.maskedPhone());
        assertEquals(600L, response.expiresInSeconds());
        assertTrue(response.verificationRequired());
        assertEquals("SMS", response.verificationChannel());
        assertNotNull(response.registrationId());
        assertFalse(response.registrationId().isBlank());
        assertEquals(List.of("+919876543210"), smsSender.phones);
        assertEquals(1, smsSender.messages.size());

        String code = extractCode(smsSender.messages.get(0));
        assertFalse(response.toString().contains(code), "API response must not contain the OTP");

        PendingRegistration stored = pendingRegistration(response.registrationId());
        assertNotNull(stored);
        assertEquals("encoded-secret", stored.encodedPassword());
        assertEquals("+919876543210", stored.phone());
        assertFalse(stored.username().contains(code));
        assertFalse(stored.email().contains(code));
        assertFalse(stored.encodedPassword().contains(code));
        assertEquals(32, stored.otpHash().length);
        assertFalse(Arrays.equals(code.getBytes(StandardCharsets.UTF_8), stored.otpHash()),
                "The pending record must hold a hash, not the code");
    }

    @Test
    void startUsesEmailWhenTheEmailProviderIsConfigured() {
        when(passwordEncoder.encode(PASSWORD)).thenReturn("encoded-secret");
        CapturingEmailSender configuredEmail = new CapturingEmailSender(true);
        RegistrationOtpService emailService = new RegistrationOtpService(
                userService, passwordEncoder, new RateLimiter(),
                new CapturingSmsSender(false), configuredEmail);

        RegistrationInitiationResponse response = emailService.start(
                new UserRegistrationRequest(
                        "newuser", "new@example.com", "+91 98765 43210", PASSWORD),
                "127.0.0.1");

        assertEquals("EMAIL", response.verificationChannel());
        assertEquals("ne****@example.com", response.maskedEmail());
        assertEquals("+91****3210", response.maskedPhone());
        assertTrue(response.verificationRequired());
        assertEquals(List.of("new@example.com"), configuredEmail.addresses);
        assertEquals(1, configuredEmail.messages.size());

        String code = extractCode(configuredEmail.messages.get(0));
        assertFalse(response.toString().contains(code), "API response must not contain the OTP");
    }

    @Test
    void verifyWithTheSmsCodeCreatesTheAccountOnlyOnce() {
        when(passwordEncoder.encode(PASSWORD)).thenReturn("encoded-secret");
        User created = mock(User.class);
        when(userService.registerVerified("newuser", "new@example.com", "encoded-secret"))
                .thenReturn(created);

        RegistrationInitiationResponse response = service.start(
                new UserRegistrationRequest(
                        "newuser", "new@example.com", "+91 98765 43210", PASSWORD),
                "127.0.0.1");
        String code = extractCode(smsSender.messages.get(0));

        User result = service.verify(
                new UserRegistrationVerifyRequest(response.registrationId(), code), "127.0.0.1");

        assertSame(created, result);
        verify(userService).registerVerified("newuser", "new@example.com", "encoded-secret");

        assertThrows(InvalidOtpException.class, () -> service.verify(
                new UserRegistrationVerifyRequest(response.registrationId(), code), "127.0.0.1"));
    }

    @Test
    void withoutAnyProviderTheAccountIsCreatedImmediately() {
        when(passwordEncoder.encode(PASSWORD)).thenReturn("encoded-secret");
        User created = mock(User.class);
        when(userService.registerVerified("newuser", "new@example.com", "encoded-secret"))
                .thenReturn(created);

        CapturingSmsSender unconfiguredSms = new CapturingSmsSender(false);
        CapturingEmailSender unconfiguredEmail = new CapturingEmailSender(false);
        RegistrationOtpService unconfigured = new RegistrationOtpService(
                userService, passwordEncoder, new RateLimiter(), unconfiguredSms, unconfiguredEmail);

        RegistrationInitiationResponse response = unconfigured.start(
                new UserRegistrationRequest(
                        "newuser", "new@example.com", "+91 98765 43210", PASSWORD),
                "127.0.0.1");

        assertFalse(response.verificationRequired());
        assertEquals(null, response.registrationId());
        assertEquals("+91****3210", response.maskedPhone());
        assertEquals("NONE", response.verificationChannel());
        assertEquals(List.of(), unconfiguredSms.phones);
        assertEquals(List.of(), unconfiguredEmail.addresses);
        verify(userService).registerVerified("newuser", "new@example.com", "encoded-secret");
    }

    @Test
    void aWrongCodeDoesNotCreateTheAccount() {
        when(passwordEncoder.encode(PASSWORD)).thenReturn("encoded-secret");

        RegistrationInitiationResponse response = service.start(
                new UserRegistrationRequest(
                        "newuser", "new@example.com", "+91 98765 43210", PASSWORD),
                "127.0.0.1");
        String code = extractCode(smsSender.messages.get(0));
        String wrongCode = code.equals("000000") ? "111111" : "000000";

        assertThrows(InvalidOtpException.class, () -> service.verify(
                new UserRegistrationVerifyRequest(response.registrationId(), wrongCode),
                "127.0.0.1"));
        verify(userService, never()).registerVerified(anyString(), anyString(), anyString());
    }

    @Test
    void theSixthStartFromTheSameIpIsRateLimited() {
        when(passwordEncoder.encode(anyString())).thenReturn("encoded");

        for (int i = 1; i <= 5; i++) {
            service.start(new UserRegistrationRequest(
                    "user" + i, "u" + i + "@example.com", "+91 90000000" + i, PASSWORD),
                    "127.0.0.1");
        }

        assertThrows(RateLimitExceededException.class, () -> service.start(
                new UserRegistrationRequest(
                        "user6", "u6@example.com", "+91 900000006", PASSWORD),
                "127.0.0.1"));
    }

    private static String extractCode(String message) {
        Matcher matcher = CODE_PATTERN.matcher(message);
        assertTrue(matcher.find(), "Message should contain a six-digit code");
        return matcher.group(1);
    }

    @SuppressWarnings("unchecked")
    private PendingRegistration pendingRegistration(String registrationId) {
        try {
            Field field = RegistrationOtpService.class.getDeclaredField("pending");
            field.setAccessible(true);
            ConcurrentHashMap<String, PendingRegistration> map =
                    (ConcurrentHashMap<String, PendingRegistration>) field.get(service);
            return map.get(registrationId);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Could not inspect pending registrations", exception);
        }
    }

    private static final class CapturingSmsSender implements SmsSender {
        private final List<String> phones = new ArrayList<>();
        private final List<String> messages = new ArrayList<>();
        private final boolean configured;

        private CapturingSmsSender() {
            this(true);
        }

        private CapturingSmsSender(boolean configured) {
            this.configured = configured;
        }

        @Override
        public boolean isConfigured() {
            return configured;
        }

        @Override
        public void send(String phoneNumber, String message) {
            phones.add(phoneNumber);
            messages.add(message);
        }
    }

    private static final class CapturingEmailSender implements EmailCodeSender {
        private final List<String> addresses = new ArrayList<>();
        private final List<String> messages = new ArrayList<>();
        private final boolean configured;

        private CapturingEmailSender(boolean configured) {
            this.configured = configured;
        }

        @Override
        public boolean isConfigured() {
            return configured;
        }

        @Override
        public void send(String emailAddress, String subject, String message) {
            addresses.add(emailAddress);
            messages.add(message);
        }
    }
}
