package com.example.ecommerce.util;

import java.net.URI;
import java.util.Locale;

/**
 * Normalises product image references so the catalog never stores a URL that points at a
 * developer machine or a specific API hostname. Legacy rows used absolute loopback URLs such
 * as {@code http://127.0.0.1:8082/uploads/product-images/catalog-140.jpg}; those become the
 * portable relative path {@code /uploads/product-images/catalog-140.jpg}. Absolute URLs that
 * target an uploaded product file are also reduced to that relative path, so the catalog keeps
 * working if the API origin changes. Public CDN URLs are kept unchanged.
 */
public final class ProductImageUrl {

    private ProductImageUrl() {
    }

    public static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return trimmed;
        }

        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException exception) {
            return trimmed;
        }

        String scheme = uri.getScheme();
        if (scheme == null
                || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
            return trimmed;
        }

        String host = uri.getHost();
        String path = uri.getRawPath();
        boolean uploadedFile = path != null && path.startsWith("/uploads/product-images/");
        if ((host == null || !isLocalHost(host)) && !uploadedFile) {
            return trimmed;
        }

        if (path == null || path.isEmpty()) {
            path = "/";
        }
        StringBuilder normalized = new StringBuilder(path);
        if (uri.getRawQuery() != null) {
            normalized.append('?').append(uri.getRawQuery());
        }
        if (uri.getRawFragment() != null) {
            normalized.append('#').append(uri.getRawFragment());
        }
        return normalized.toString();
    }

    public static boolean isLocalHost(String host) {
        String normalized = host.toLowerCase(Locale.ROOT);
        if (normalized.startsWith("[") && normalized.endsWith("]")) {
            normalized = normalized.substring(1, normalized.length() - 1);
        }
        return "localhost".equals(normalized)
                || "0.0.0.0".equals(normalized)
                || "::1".equals(normalized)
                || normalized.startsWith("127.");
    }
}
