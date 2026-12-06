package com.example.ecommerce.admincontrollers;

import com.example.ecommerce.adminservices.AdminProductImportService;
import com.example.ecommerce.adminservices.AdminProductService;
import com.example.ecommerce.dto.AdminProductResponse;
import com.example.ecommerce.dto.ProductImportResponse;
import com.example.ecommerce.dto.ProductWriteRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/admin/products")
public class AdminProductController {
    private static final MediaType EXCEL_TYPE =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final AdminProductService adminProductService;
    private final AdminProductImportService adminProductImportService;

    public AdminProductController(AdminProductService adminProductService,
                                  AdminProductImportService adminProductImportService) {
        this.adminProductService = adminProductService;
        this.adminProductImportService = adminProductImportService;
    }

    @GetMapping
    public List<AdminProductResponse> getProducts() {
        return adminProductService.getProducts();
    }

    @DeleteMapping
    public Map<String, Integer> deleteAll() {
        return Map.of("deleted", adminProductService.deleteAll());
    }

    @GetMapping(value = "/import/template", produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    public ResponseEntity<byte[]> downloadImportTemplate() {
        byte[] template = adminProductImportService.buildTemplate();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("product-import-template.xlsx").build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(EXCEL_TYPE)
                .contentLength(template.length)
                .body(template);
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ProductImportResponse importProducts(@RequestPart("file") MultipartFile file) {
        return new ProductImportResponse(adminProductImportService.importProducts(file));
    }

    @PostMapping
    public ResponseEntity<AdminProductResponse> create(@Valid @RequestBody ProductWriteRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminProductService.create(request));
    }

    @PutMapping("/{id}")
    public AdminProductResponse update(@PathVariable Long id,
                                  @Valid @RequestBody ProductWriteRequest request) {
        return adminProductService.update(id, request);
    }

    @PostMapping(value = "/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AdminProductResponse uploadImages(@PathVariable Long id,
                                        @RequestPart("images") List<MultipartFile> images) {
        return adminProductService.addImages(id, images);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        adminProductService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
