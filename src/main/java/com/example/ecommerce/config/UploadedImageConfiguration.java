package com.example.ecommerce.config;

import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class UploadedImageConfiguration implements WebMvcConfigurer {
    private final String uploadDirectory;
    private final String paymentProofDirectory;

    public UploadedImageConfiguration(
            @Value("${app.upload-dir:uploads/product-images}") String uploadDirectory,
            @Value("${app.payment-upload-dir:uploads/payment-proofs}") String paymentProofDirectory) {
        this.uploadDirectory = resourceLocation(uploadDirectory);
        this.paymentProofDirectory = resourceLocation(paymentProofDirectory);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/uploads/product-images/**")
                .addResourceLocations(uploadDirectory);
        registry.addResourceHandler("/uploads/payment-proofs/**")
                .addResourceLocations(paymentProofDirectory);
    }

    private String resourceLocation(String directory) {
        String location = Path.of(directory).toAbsolutePath().normalize().toUri().toString();
        return location.endsWith("/") ? location : location + "/";
    }
}
