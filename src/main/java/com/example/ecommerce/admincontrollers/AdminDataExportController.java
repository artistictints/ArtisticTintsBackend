package com.example.ecommerce.admincontrollers;

import com.example.ecommerce.adminservices.AdminDataExportService;
import java.time.LocalDate;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/data")
public class AdminDataExportController {
    private static final MediaType EXCEL_TYPE =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final AdminDataExportService adminDataExportService;

    public AdminDataExportController(AdminDataExportService adminDataExportService) {
        this.adminDataExportService = adminDataExportService;
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportExcel() {
        byte[] workbook = adminDataExportService.buildWorkbook();
        String filename = "artistic-tints-data-" + LocalDate.now() + ".xlsx";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(EXCEL_TYPE)
                .contentLength(workbook.length)
                .body(workbook);
    }
}
