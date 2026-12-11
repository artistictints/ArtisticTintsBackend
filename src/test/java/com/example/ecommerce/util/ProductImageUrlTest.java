package com.example.ecommerce.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class ProductImageUrlTest {

    @Test
    void rewritesLoopbackHostsToPortableRelativePaths() {
        assertEquals("/uploads/product-images/catalog-140.jpg",
                ProductImageUrl.normalize("http://127.0.0.1:8082/uploads/product-images/catalog-140.jpg"));
        assertEquals("/uploads/product-images/catalog-140.jpg",
                ProductImageUrl.normalize("http://localhost:8082/uploads/product-images/catalog-140.jpg"));
        assertEquals("/uploads/product-images/catalog-140.jpg",
                ProductImageUrl.normalize("https://LOCALHOST/uploads/product-images/catalog-140.jpg"));
        assertEquals("/uploads/product-images/catalog-140.jpg",
                ProductImageUrl.normalize("http://0.0.0.0:8082/uploads/product-images/catalog-140.jpg"));
        assertEquals("/uploads/product-images/catalog-140.jpg",
                ProductImageUrl.normalize("http://[::1]:8082/uploads/product-images/catalog-140.jpg"));
        assertEquals("/uploads/product-images/catalog-140.jpg",
                ProductImageUrl.normalize("http://127.9.9.9:8082/uploads/product-images/catalog-140.jpg"));
    }

    @Test
    void reducesAbsoluteUploadedFileUrlsFromAnyHostToRelativePaths() {
        assertEquals("/uploads/product-images/catalog-140.jpg",
                ProductImageUrl.normalize("https://artistic-tints-api.onrender.com/uploads/product-images/catalog-140.jpg"));
        assertEquals("/uploads/product-images/catalog-140.jpg",
                ProductImageUrl.normalize("https://artistic-tints-web.onrender.com/uploads/product-images/catalog-140.jpg"));
    }

    @Test
    void preservesQueryStringWhenRewriting() {
        assertEquals("/uploads/product-images/catalog-140.jpg?version=2",
                ProductImageUrl.normalize("http://127.0.0.1:8082/uploads/product-images/catalog-140.jpg?version=2"));
    }

    @Test
    void keepsPublicAndRelativeReferencesUnchanged() {
        assertEquals("https://cdn.phototourl.com/anon/example.jpg",
                ProductImageUrl.normalize("https://cdn.phototourl.com/anon/example.jpg"));
        assertEquals("https://images.unsplash.com/photo-1?w=1200",
                ProductImageUrl.normalize("https://images.unsplash.com/photo-1?w=1200"));
        assertEquals("/uploads/product-images/imported-85.jpg",
                ProductImageUrl.normalize("/uploads/product-images/imported-85.jpg"));
    }

    @Test
    void trimsBlankInputAndLeavesUnparseableValuesAlone() {
        assertNull(ProductImageUrl.normalize(null));
        assertEquals("", ProductImageUrl.normalize("  "));
        assertEquals("/uploads/product-images/x.jpg",
                ProductImageUrl.normalize("  /uploads/product-images/x.jpg  "));
        assertEquals("data:image/png;base64,AAAA", ProductImageUrl.normalize("data:image/png;base64,AAAA"));
        assertEquals("not a url", ProductImageUrl.normalize("not a url"));
    }
}
