package com.example.ecommerce.filter;

import com.example.ecommerce.dto.ApiErrorResponse;
import com.example.ecommerce.entity.Role;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.entity.UserToken;
import com.example.ecommerce.auth.JwtService;
import com.example.ecommerce.repository.TokenRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class AuthenticationFilter extends OncePerRequestFilter {
    public static final String AUTHENTICATED_USER_ATTRIBUTE = "authenticatedUser";
    public static final String AUTHENTICATED_ROLE_ATTRIBUTE = "authenticatedRole";

    private static final String TOKEN_COOKIE_NAME = "authToken";

    private final JwtService jwtService;
    private final TokenRepository tokenRepository;
    private final ObjectMapper objectMapper;
    private final Set<String> allowedOrigins;
    private final List<Pattern> allowedOriginPatterns;

    public AuthenticationFilter(JwtService jwtService, TokenRepository tokenRepository,
                                ObjectMapper objectMapper,
                                @Value("${app.cors.allowed-origins:}") String allowedOrigins,
                                @Value("${app.cors.allowed-origin-patterns:}") String allowedOriginPatterns) {
        this.jwtService = jwtService;
        this.tokenRepository = tokenRepository;
        this.objectMapper = objectMapper;
        this.allowedOrigins = new HashSet<>();
        for (String origin : parseCsv(allowedOrigins)) {
            this.allowedOrigins.add(origin.toLowerCase(Locale.ROOT));
        }
        this.allowedOriginPatterns = new ArrayList<>();
        for (String pattern : parseCsv(allowedOriginPatterns)) {
            this.allowedOriginPatterns.add(toOriginPattern(pattern));
        }
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        addCorsHeaders(request, response);

        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            response.setStatus(HttpServletResponse.SC_NO_CONTENT);
            return;
        }

        String path = getRequestPath(request);
        if (isPublicEndpoint(path, request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = readAuthCookie(request);
        if (token == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Missing or invalid authentication token");
            return;
        }

        Claims claims;
        try {
            claims = jwtService.parseClaims(token);
        } catch (JwtException | IllegalArgumentException exception) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Missing or invalid authentication token");
            return;
        }

        UserToken storedToken = tokenRepository.findByTokenAndExpiresAtAfter(token, Instant.now())
                .orElse(null);
        if (storedToken == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Missing or invalid authentication token");
            return;
        }

        User user = storedToken.getUser();
        String tokenRole = claims.get("role", String.class);
        if (!user.getUsername().equals(claims.getSubject())
                || tokenRole == null
                || !user.getRole().name().equals(tokenRole)) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Missing or invalid authentication token");
            return;
        }

        if (path.startsWith("/admin") && user.getRole() != Role.ADMIN) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "Admin access required");
            return;
        }

        request.setAttribute(AUTHENTICATED_USER_ATTRIBUTE, user);
        request.setAttribute(AUTHENTICATED_ROLE_ATTRIBUTE, user.getRole());
        filterChain.doFilter(request, response);
    }

    private String getRequestPath(HttpServletRequest request) {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
            path = path.substring(contextPath.length());
        }
        if (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        return path;
    }
    private boolean isPublicEndpoint(String path, String method) {
        return "/api/users/register".equals(path)
                || "/api/auth/login".equals(path)
                || "/admin/auth/login".equals(path)
                || ("/api/products".equals(path)
                && ("GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method)))
                || ("/api/categories".equals(path)
                && ("GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method)))
                || ("/api/feedback".equals(path) && "POST".equalsIgnoreCase(method))
                || (path.startsWith("/uploads/product-images/")
                && ("GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method)))
                || (path.startsWith("/uploads/payment-proofs/")
                && ("GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method)));
    }

    private String readAuthCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (TOKEN_COOKIE_NAME.equals(cookie.getName()) && !cookie.getValue().isBlank()) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private void addCorsHeaders(HttpServletRequest request, HttpServletResponse response) {
        response.addHeader(HttpHeaders.VARY, HttpHeaders.ORIGIN);
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (isAllowedOrigin(origin)) {
            response.setHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin);
            response.setHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true");
            response.setHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS,
                    "GET, POST, PUT, PATCH, DELETE, OPTIONS");
            response.setHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS,
                    "Content-Type, Accept, Authorization");
            response.setHeader(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, "Content-Disposition");
            response.setHeader(HttpHeaders.ACCESS_CONTROL_MAX_AGE, "3600");
        }
    }

    private boolean isAllowedOrigin(String origin) {
        if (origin == null || origin.isBlank()) {
            return false;
        }
        if (allowedOrigins.contains(origin.toLowerCase(Locale.ROOT))) {
            return true;
        }
        for (Pattern pattern : allowedOriginPatterns) {
            if (pattern.matcher(origin).matches()) {
                return true;
            }
        }
        return false;
    }

    private static List<String> parseCsv(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .toList();
    }

    private static Pattern toOriginPattern(String glob) {
        StringBuilder regex = new StringBuilder("^");
        for (char character : glob.trim().toCharArray()) {
            if (character == '*') {
                regex.append(".*");
            } else if ("\\.[]{}()+-^$|?".indexOf(character) >= 0) {
                regex.append('\\').append(character);
            } else {
                regex.append(character);
            }
        }
        regex.append('$');
        return Pattern.compile(regex.toString(), Pattern.CASE_INSENSITIVE);
    }

    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), new ApiErrorResponse(message));
    }
}




