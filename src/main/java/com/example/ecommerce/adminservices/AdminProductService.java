package com.example.ecommerce.adminservices;

import com.example.ecommerce.dto.AdminProductResponse;
import com.example.ecommerce.dto.ProductWriteRequest;
import com.example.ecommerce.entity.Category;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.entity.ProductImage;
import com.example.ecommerce.repository.CartItemRepository;
import com.example.ecommerce.repository.CategoryRepository;
import com.example.ecommerce.repository.ProductRepository;
import com.example.ecommerce.util.ProductImageUrl;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminProductService {
    private static final long MAX_IMAGE_SIZE = 5L * 1024 * 1024;

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final CartItemRepository cartItemRepository;
    private final Path imageDirectory;

    public AdminProductService(ProductRepository productRepository,
                               CategoryRepository categoryRepository,
                               CartItemRepository cartItemRepository,
                               @Value("${app.upload-dir:uploads/product-images}") String uploadDirectory) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.cartItemRepository = cartItemRepository;
        this.imageDirectory = Path.of(uploadDirectory).toAbsolutePath().normalize();
    }

    @Transactional(readOnly = true)
    public List<AdminProductResponse> getProducts() {
        return productRepository.findCatalogProducts(null).stream().map(this::toResponse).toList();
    }

    @Transactional
    public AdminProductResponse create(ProductWriteRequest request) {
        validateWriteRequest(request);
        Category category = findCategory(request.categoryId());
        Product product = new Product(request.name().trim(), request.description().trim(),
                request.price(), request.stock());
        product.setCategory(category);
        product.addImage(new ProductImage(request.imageUrl().trim()));
        return toResponse(productRepository.save(product));
    }

    @Transactional
    public AdminProductResponse update(Long id, ProductWriteRequest request) {
        validateWriteRequest(request);
        Product product = findProduct(id);
        product.setName(request.name().trim());
        product.setDescription(request.description().trim());
        product.setPrice(request.price());
        product.setStock(request.stock());
        product.setCategory(findCategory(request.categoryId()));
        product.getImages().clear();
        product.addImage(new ProductImage(request.imageUrl().trim()));
        return toResponse(productRepository.save(product));
    }

    @Transactional
    public AdminProductResponse addImages(Long id, List<MultipartFile> files) {
        Product product = findProduct(id);
        if (files == null || files.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose at least one image to upload");
        }
        for (MultipartFile file : files) {
            String contentType = validateImage(file);
            String extension = switch (contentType) {
                case "image/jpeg" -> ".jpg";
                case "image/png" -> ".png";
                case "image/webp" -> ".webp";
                case "image/gif" -> ".gif";
                default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Use a JPEG, PNG, WebP, or GIF image");
            };
            String filename = UUID.randomUUID() + extension;
            try {
                Files.createDirectories(imageDirectory);
                file.transferTo(imageDirectory.resolve(filename));
            } catch (IOException exception) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "Unable to save uploaded image", exception);
            }
            product.addImage(new ProductImage("/uploads/product-images/" + filename));
        }
        return toResponse(productRepository.save(product));
    }

    @Transactional
    public void delete(Long id) {
        Product product = findProduct(id);
        cartItemRepository.deleteByProduct_Id(id);
        product.softDelete();
        productRepository.save(product);
    }

    @Transactional
    public int deleteAll() {
        List<Product> products = productRepository.findCatalogProducts(null);
        for (Product product : products) {
            cartItemRepository.deleteByProduct_Id(product.getId());
            product.softDelete();
        }
        if (!products.isEmpty()) {
            productRepository.saveAll(products);
        }
        return products.size();
    }

    private void validateWriteRequest(ProductWriteRequest request) {
        if (request.name() == null || request.name().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product name is required");
        }
        if (request.description() == null || request.description().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Description is required");
        }
        if (request.price() == null || request.price().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Price must be greater than zero");
        }
        if (request.stock() == null || request.stock() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Stock cannot be negative");
        }
        if (request.categoryId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category is required");
        }
        if (request.imageUrl() == null || request.imageUrl().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image link is required");
        }
        String imageUrl = ProductImageUrl.normalize(request.imageUrl());
        if (!imageUrl.matches("(?i)^https?://\\S+$") && !imageUrl.startsWith("/uploads/")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Image link must be a public http:// or https:// URL or an /uploads/... path");
        }
    }

    private String validateImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Uploaded image is empty");
        }
        if (file.getSize() > MAX_IMAGE_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Each image must be 5 MB or smaller");
        }
        return detectImageType(file);
    }

    private String detectImageType(MultipartFile file) {
        byte[] header;
        try (InputStream input = file.getInputStream()) {
            header = input.readNBytes(12);
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Unable to read the uploaded image", exception);
        }
        if (header.length >= 3 && (header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8
                && (header[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (header.length >= 8 && (header[0] & 0xFF) == 0x89 && header[1] == 0x50
                && header[2] == 0x4E && header[3] == 0x47 && header[4] == 0x0D
                && header[5] == 0x0A && header[6] == 0x1A && header[7] == 0x0A) {
            return "image/png";
        }
        if (header.length >= 6 && header[0] == 'G' && header[1] == 'I' && header[2] == 'F'
                && header[3] == '8' && (header[4] == '7' || header[4] == '9') && header[5] == 'a') {
            return "image/gif";
        }
        if (header.length >= 12 && "RIFF".equals(new String(header, 0, 4, java.nio.charset.StandardCharsets.US_ASCII))
                && "WEBP".equals(new String(header, 8, 4, java.nio.charset.StandardCharsets.US_ASCII))) {
            return "image/webp";
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Use a JPEG, PNG, WebP, or GIF image");
    }

    private Product findProduct(Long id) {
        return productRepository.findDetailedById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
    }

    private Category findCategory(Long id) {
        return categoryRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Unknown category. Choose an existing category"));
    }

    private AdminProductResponse toResponse(Product product) {
        return new AdminProductResponse(product.getId(), product.getName(), product.getDescription(),
                product.getPrice(), product.getStock(), product.getCategory().getId(), product.getCategory().getName(),
                product.getImages().stream().map(ProductImage::getImageUrl).toList());
    }
}
