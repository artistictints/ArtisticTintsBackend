package com.example.ecommerce.controller;

import com.example.ecommerce.dto.ApiErrorResponse;
import com.example.ecommerce.dto.UserProfileResponse;
import com.example.ecommerce.dto.UserRegistrationRequest;
import com.example.ecommerce.dto.UserRegistrationResponse;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.filter.AuthenticationFilter;
import com.example.ecommerce.service.DuplicateUserException;
import com.example.ecommerce.service.InvalidCredentialsException;
import com.example.ecommerce.service.UserService;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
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

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public UserProfileResponse currentUser(
            @RequestAttribute(AuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) User user) {
        return new UserProfileResponse(user.getUsername(), user.getRole());
    }

    /**
     * Creates a customer account immediately. There is no SMS or email
     * verification step: the username, email, and password are validated and the
     * password is hashed with BCrypt before the row is saved.
     */
    @PostMapping("/register")
    public ResponseEntity<UserRegistrationResponse> register(
            @Valid @RequestBody UserRegistrationRequest request) {
        User user = userService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(UserRegistrationResponse.from(user));
    }
}

@RestControllerAdvice
class ApiExceptionHandler {
    @ExceptionHandler(DuplicateUserException.class)
    public ResponseEntity<ApiErrorResponse> handleDuplicate(DuplicateUserException exception) {
        return ResponseEntity.badRequest().body(new ApiErrorResponse(exception.getMessage()));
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
