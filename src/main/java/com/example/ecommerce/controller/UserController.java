package com.example.ecommerce.controller;

import com.example.ecommerce.auth.EmailDeliveryException;
import com.example.ecommerce.auth.InvalidOtpException;
import com.example.ecommerce.auth.InvalidPhoneNumberException;
import com.example.ecommerce.auth.RateLimitExceededException;
import com.example.ecommerce.auth.RegistrationOtpService;
import com.example.ecommerce.auth.SmsDeliveryException;
import com.example.ecommerce.dto.ApiErrorResponse;
import com.example.ecommerce.dto.RegistrationInitiationResponse;
import com.example.ecommerce.dto.UserProfileResponse;
import com.example.ecommerce.dto.UserRegistrationRequest;
import com.example.ecommerce.dto.UserRegistrationResponse;
import com.example.ecommerce.dto.UserRegistrationVerifyRequest;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.filter.AuthenticationFilter;
import com.example.ecommerce.service.DuplicateUserException;
import com.example.ecommerce.service.InvalidCredentialsException;
import com.example.ecommerce.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService userService;
    private final RegistrationOtpService registrationOtpService;

    public UserController(UserService userService, RegistrationOtpService registrationOtpService) {
        this.userService = userService;
        this.registrationOtpService = registrationOtpService;
    }

    @GetMapping("/me")
    public UserProfileResponse currentUser(
            @RequestAttribute(AuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) User user) {
        return new UserProfileResponse(user.getUsername(), user.getRole());
    }

    /**
     * Starts a registration and sends a one-time code by SMS. The response
     * contains only an opaque reference and a masked phone number.
     */
    @PostMapping("/register")
    public ResponseEntity<RegistrationInitiationResponse> register(
            @Valid @RequestBody UserRegistrationRequest request, HttpServletRequest httpRequest) {
        RegistrationInitiationResponse response = registrationOtpService.start(request, clientKey(httpRequest));
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    /**
     * Completes a registration after the user submits the SMS code.
     */
    @PostMapping("/register/verify")
    public ResponseEntity<UserRegistrationResponse> verifyRegistration(
            @Valid @RequestBody UserRegistrationVerifyRequest request, HttpServletRequest httpRequest) {
        User user = registrationOtpService.verify(request, clientKey(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(UserRegistrationResponse.from(user));
    }

    private String clientKey(HttpServletRequest request) {
        String remoteAddress = request.getRemoteAddr();
        return remoteAddress == null || remoteAddress.isBlank() ? "unknown" : remoteAddress;
    }
}

@RestControllerAdvice
class ApiExceptionHandler {
    @ExceptionHandler(DuplicateUserException.class)
    public ResponseEntity<ApiErrorResponse> handleDuplicate(DuplicateUserException exception) {
        return ResponseEntity.badRequest().body(new ApiErrorResponse(exception.getMessage()));
    }

    @ExceptionHandler(InvalidPhoneNumberException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidPhone(InvalidPhoneNumberException exception) {
        return ResponseEntity.badRequest().body(new ApiErrorResponse(exception.getMessage()));
    }

    @ExceptionHandler(InvalidOtpException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidOtp(InvalidOtpException exception) {
        return ResponseEntity.badRequest().body(new ApiErrorResponse(exception.getMessage()));
    }

    @ExceptionHandler(SmsDeliveryException.class)
    public ResponseEntity<ApiErrorResponse> handleSmsDelivery(SmsDeliveryException exception) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ApiErrorResponse(exception.getMessage()));
    }

    @ExceptionHandler(EmailDeliveryException.class)
    public ResponseEntity<ApiErrorResponse> handleEmailDelivery(EmailDeliveryException exception) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ApiErrorResponse(exception.getMessage()));
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ApiErrorResponse> handleRateLimit(RateLimitExceededException exception) {
        long retryAfter = exception.retryAfterSeconds();
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(retryAfter))
                .body(new ApiErrorResponse(
                        "Too many attempts. Please try again in " + retryAfter + " seconds."));
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidCredentials(InvalidCredentialsException exception) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new ApiErrorResponse("Invalid username or password"));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .findFirst().map(error -> error.getDefaultMessage()).orElse("Request is invalid");
        return ResponseEntity.badRequest().body(new ApiErrorResponse(message));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleUniqueConflict(DataIntegrityViolationException exception) {
        return ResponseEntity.badRequest()
                .body(new ApiErrorResponse("Username or email is already in use"));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiErrorResponse> handleResponseStatus(ResponseStatusException exception) {
        String message = exception.getReason() == null ? "The request could not be completed" : exception.getReason();
        return ResponseEntity.status(exception.getStatusCode()).body(new ApiErrorResponse(message));
    }
}
