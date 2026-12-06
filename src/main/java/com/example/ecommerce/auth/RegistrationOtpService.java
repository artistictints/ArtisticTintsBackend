package com.example.ecommerce.auth;

import com.example.ecommerce.dto.RegistrationInitiationResponse;
import com.example.ecommerce.dto.UserRegistrationRequest;
import com.example.ecommerce.dto.UserRegistrationVerifyRequest;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.service.DuplicateUserException;
import com.example.ecommerce.service.UserService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Runs the two-step new-registration flow.
 *
 * <p>Starting a registration validates the details, rate-limits the caller,
 * hashes the password immediately, generates a random six-digit code, and
 * sends it by email (preferred) or SMS. Only a salted hash of the code is held,
 * in memory, for ten minutes. Verifying compares the submitted code in constant
 * time and only then creates the customer row. Nothing about the code is
 * persisted or logged.</p>
 */
@Service
public class RegistrationOtpService {
    private static final Duration OTP_LIFETIME = Duration.ofMinutes(10);
    private static final int OTP_BOUND = 1_000_000;
    private static final int MAX_PENDING = 10_000;

    private static final Duration IP_WINDOW = Duration.ofMinutes(15);
    private static final Duration IDENTITY_WINDOW = Duration.ofHours(1);
    private static final Duration VERIFY_WINDOW = Duration.ofMinutes(15);

    private static final String CHANNEL_EMAIL = "EMAIL";
    private static final String CHANNEL_SMS = "SMS";
    private static final String CHANNEL_NONE = "NONE";

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final RateLimiter rateLimiter;
    private final SmsSender smsSender;
    private final EmailCodeSender emailSender;
    private final SecureRandom secureRandom = new SecureRandom();
    private final ConcurrentHashMap<String, PendingRegistration> pending = new ConcurrentHashMap<>();

    public RegistrationOtpService(UserService userService, PasswordEncoder passwordEncoder,
                                  RateLimiter rateLimiter, SmsSender smsSender,
                                  EmailCodeSender emailSender) {
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.rateLimiter = rateLimiter;
        this.smsSender = smsSender;
        this.emailSender = emailSender;
    }

    public RegistrationInitiationResponse start(UserRegistrationRequest request, String clientKey) {
        String username = request.username().trim();
        String email = request.email().trim();
        String phone = PhoneNumber.normalize(request.phone());

        // Keep the existing duplicate behaviour before anything is sent.
        userService.ensureRegistrationAvailable(username, email);

        rateLimiter.check("register:ip:" + clientKey, 5, IP_WINDOW);
        rateLimiter.check("register:phone:" + phone, 3, IDENTITY_WINDOW);
        rateLimiter.check("register:email:" + email.toLowerCase(Locale.ROOT), 3, IDENTITY_WINDOW);
        rateLimiter.check("register:user:" + username.toLowerCase(Locale.ROOT), 3, IDENTITY_WINDOW);

        removeExpired();
        if (pending.size() >= MAX_PENDING) {
            throw new RateLimitExceededException(60);
        }

        String encodedPassword = passwordEncoder.encode(request.password());
        String maskedPhone = PhoneNumber.mask(phone);
        String maskedEmail = maskEmail(email);

        // Email is preferred because it works on Render's free plan, where
        // outbound SMTP is blocked. SMS stays as a fallback, and without any
        // configured provider the account is created immediately so sign-ups
        // never fail.
        boolean useEmail = emailSender.isConfigured();
        boolean useSms = !useEmail && smsSender.isConfigured();
        if (!useEmail && !useSms) {
            userService.registerVerified(username, email, encodedPassword);
            return new RegistrationInitiationResponse(
                    null, maskedPhone, 0L, false, CHANNEL_NONE, maskedEmail);
        }

        byte[] salt = randomBytes(16);
        String code = generateCode();
        Instant expiresAt = Instant.now().plus(OTP_LIFETIME);
        String registrationId = UUID.randomUUID().toString();

        PendingRegistration registration = new PendingRegistration(
                registrationId,
                username,
                email,
                phone,
                encodedPassword,
                salt,
                hash(code, salt),
                expiresAt);
        pending.put(registrationId, registration);

        String message = "Your Artistic Tints verification code is " + code
                + ". It expires in 10 minutes. Do not share it.";
        try {
            if (useEmail) {
                emailSender.send(email, "Your Artistic Tints verification code", message);
            } else {
                smsSender.send(phone, message);
            }
        } catch (RuntimeException exception) {
            pending.remove(registrationId);
            throw exception;
        }

        return new RegistrationInitiationResponse(
                registrationId,
                maskedPhone,
                OTP_LIFETIME.toSeconds(),
                true,
                useEmail ? CHANNEL_EMAIL : CHANNEL_SMS,
                maskedEmail);
    }

    public User verify(UserRegistrationVerifyRequest request, String clientKey) {
        String registrationId = request.registrationId().trim();
        rateLimiter.check("register-verify:ip:" + clientKey, 10, VERIFY_WINDOW);

        PendingRegistration registration = pending.get(registrationId);
        if (registration == null) {
            throw new InvalidOtpException(
                    "This verification code is no longer valid. Please sign up again.");
        }
        if (Instant.now().isAfter(registration.expiresAt())) {
            pending.remove(registrationId, registration);
            throw new InvalidOtpException(
                    "This verification code has expired. Please sign up again.");
        }

        rateLimiter.check("register-verify:id:" + registrationId, 5, OTP_LIFETIME);

        byte[] candidate = hash(request.code().trim(), registration.salt());
        if (!MessageDigest.isEqual(candidate, registration.otpHash())) {
            throw new InvalidOtpException("The verification code is incorrect. Please try again.");
        }
        if (!pending.remove(registrationId, registration)) {
            throw new InvalidOtpException(
                    "This verification code is no longer valid. Please sign up again.");
        }

        try {
            return userService.registerVerified(
                    registration.username(), registration.email(), registration.encodedPassword());
        } catch (DuplicateUserException exception) {
            throw exception;
        }
    }

    private void removeExpired() {
        Instant now = Instant.now();
        pending.entrySet().removeIf(entry -> now.isAfter(entry.getValue().expiresAt()));
    }

    private String generateCode() {
        return String.format(Locale.ROOT, "%06d", secureRandom.nextInt(OTP_BOUND));
    }

    private byte[] randomBytes(int length) {
        byte[] bytes = new byte[length];
        secureRandom.nextBytes(bytes);
        return bytes;
    }

    private static String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 0) {
            return "****";
        }
        String local = email.substring(0, at);
        String visible = local.substring(0, Math.min(2, local.length()));
        return visible + "****" + email.substring(at);
    }

    private static byte[] hash(String code, byte[] salt) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(salt);
            return digest.digest(code.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}
