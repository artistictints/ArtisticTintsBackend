package com.example.ecommerce.adminservices;

import com.example.ecommerce.dto.ProductWriteRequest;
import com.example.ecommerce.entity.Category;
import com.example.ecommerce.repository.CategoryRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminProductImportService {
    private static final String PRODUCTS_SHEET = "Products";
    private static final String IMAGES_SHEET = "Product Images";
    private static final Set<String> REQUIRED_HEADERS = Set.of("name", "description", "price", "stock", "category");

    private final AdminProductService adminProductService;
    private final CategoryRepository categoryRepository;
    private final DataFormatter formatter = new DataFormatter();

    public AdminProductImportService(AdminProductService adminProductService,
                                     CategoryRepository categoryRepository) {
        this.adminProductService = adminProductService;
        this.categoryRepository = categoryRepository;
    }

    @Transactional
    public int importProducts(MultipartFile file) {
        validateFile(file);
        try (InputStream input = file.getInputStream();
             Workbook workbook = WorkbookFactory.create(input)) {
            ImageFallbacks fallbacks = readImageFallbacks(workbook);
            Sheet sheet = findSheet(workbook);
            HeaderMap header = findHeader(sheet);
            int imported = 0;

            for (int rowIndex = header.rowIndex() + 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                Row row = sheet.getRow(rowIndex);
                if (row == null || isBlank(row, header)) {
                    continue;
                }

                int excelRow = rowIndex + 1;
                String name = value(row, header.indexOf("name"));
                String description = value(row, header.indexOf("description"));
                String priceText = value(row, header.indexOf("price"));
                String stockText = value(row, header.indexOf("stock"));
                String categoryName = value(row, header.indexOf("category"));
                String imageUrl = value(row, header.indexOf("image"));

                if (imageUrl.isBlank()) {
                    imageUrl = fallbacks.byProductId().get(value(row, header.indexOf("id")));
                }
                if (imageUrl.isBlank()) {
                    imageUrl = fallbacks.byProductName().get(name.toLowerCase(Locale.ROOT));
                }

                BigDecimal price = parseDecimal(priceText, excelRow, "Price");
                Integer stock = parseInteger(stockText, excelRow, "Stock");
                Category category = findCategory(categoryName, excelRow);

                ProductWriteRequest request = new ProductWriteRequest(
                        name, description, price, stock, category.getId(), imageUrl);
                try {
                    adminProductService.create(request);
                } catch (ResponseStatusException exception) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Row " + excelRow + ": " + exception.getReason(), exception);
                }
                imported++;
            }

            if (imported == 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No product rows found to import");
            }
            return imported;
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Unable to read the Excel file", exception);
        }
    }

    public byte[] buildTemplate() {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet(PRODUCTS_SHEET);
            String[] headers = {"Name", "Description", "Price", "Stock", "Category", "Image URL"};
            CellStyle headerStyle = workbook.createCellStyle();
            Font font = workbook.createFont();
            font.setBold(true);
            headerStyle.setFont(font);

            Row headerRow = sheet.createRow(0);
            for (int column = 0; column < headers.length; column++) {
                Cell cell = headerRow.createCell(column);
                cell.setCellValue(headers[column]);
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(column, Math.min(12000, Math.max(3000, (headers[column].length() + 4) * 256)));
            }
            sheet.createFreezePane(0, 1);

            Sheet instructions = workbook.createSheet("Instructions");
            String[] notes = {
                    "Fill one product per row in the Products sheet.",
                    "Category must exactly match an existing active category name (ignoring case).",
                    "Image URL must be a public http:// or https:// link.",
                    "If the workbook also has a Product Images sheet, its first image is used when Image URL is blank.",
                    "Nothing is imported if any row is invalid."
            };
            for (int index = 0; index < notes.length; index++) {
                instructions.createRow(index).createCell(0).setCellValue(notes[index]);
            }
            instructions.setColumnWidth(0, 14000);

            try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                workbook.write(output);
                return output.toByteArray();
            }
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to build the product import template", exception);
        }
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an Excel file to import");
        }
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        if (!filename.endsWith(".xlsx") && !filename.endsWith(".xls")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload an Excel file (.xlsx or .xls)");
        }
    }

    private Sheet findSheet(Workbook workbook) {
        Sheet sheet = workbook.getSheet(PRODUCTS_SHEET);
        if (sheet == null && workbook.getNumberOfSheets() > 0) {
            sheet = workbook.getSheetAt(0);
        }
        if (sheet == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The Excel workbook is empty");
        }
        return sheet;
    }

    private HeaderMap findHeader(Sheet sheet) {
        int lastRow = Math.min(sheet.getLastRowNum(), 9);
        for (int rowIndex = 0; rowIndex <= lastRow; rowIndex++) {
            Row row = sheet.getRow(rowIndex);
            if (row == null) {
                continue;
            }
            Map<String, Integer> indexes = headerIndexes(row);
            if (REQUIRED_HEADERS.stream().allMatch(indexes::containsKey)) {
                return new HeaderMap(rowIndex, indexes);
            }
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Products sheet must include Name, Description, Price, Stock, and Category columns");
    }

    private ImageFallbacks readImageFallbacks(Workbook workbook) {
        Map<String, String> byProductId = new HashMap<>();
        Map<String, String> byProductName = new HashMap<>();
        Sheet sheet = workbook.getSheet(IMAGES_SHEET);
        if (sheet == null) {
            return new ImageFallbacks(byProductId, byProductName);
        }

        HeaderMap header = null;
        int lastRow = Math.min(sheet.getLastRowNum(), 9);
        for (int rowIndex = 0; rowIndex <= lastRow; rowIndex++) {
            Row row = sheet.getRow(rowIndex);
            if (row == null) {
                continue;
            }
            Map<String, Integer> indexes = headerIndexes(row);
            if (indexes.containsKey("image") && (indexes.containsKey("id") || indexes.containsKey("name"))) {
                header = new HeaderMap(rowIndex, indexes);
                break;
            }
        }
        if (header == null) {
            return new ImageFallbacks(byProductId, byProductName);
        }

        for (int rowIndex = header.rowIndex() + 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
            Row row = sheet.getRow(rowIndex);
            if (row == null || isBlank(row, header)) {
                continue;
            }
            String url = value(row, header.indexOf("image"));
            if (url.isBlank()) {
                continue;
            }
            String id = value(row, header.indexOf("id"));
            String name = value(row, header.indexOf("name"));
            if (!id.isBlank()) {
                byProductId.putIfAbsent(id, url);
            }
            if (!name.isBlank()) {
                byProductName.putIfAbsent(name.toLowerCase(Locale.ROOT), url);
            }
        }
        return new ImageFallbacks(byProductId, byProductName);
    }

    private Map<String, Integer> headerIndexes(Row row) {
        Map<String, Integer> indexes = new HashMap<>();
        for (Cell cell : row) {
            String normalized = formatter.formatCellValue(cell).trim().toLowerCase(Locale.ROOT)
                    .replaceAll("[^a-z0-9]", "");
            String key = headerKey(normalized);
            if (key != null) {
                indexes.putIfAbsent(key, cell.getColumnIndex());
            }
        }
        return indexes;
    }

    private String headerKey(String normalized) {
        return switch (normalized) {
            case "name", "productname" -> "name";
            case "description" -> "description";
            case "price" -> "price";
            case "stock" -> "stock";
            case "category", "categoryname" -> "category";
            case "imageurl", "image", "imagelink", "publicimageurl", "url" -> "image";
            case "id", "productid" -> "id";
            default -> null;
        };
    }

    private boolean isBlank(Row row, HeaderMap header) {
        for (Integer index : header.indexes().values()) {
            if (!value(row, index).isBlank()) {
                return false;
            }
        }
        return true;
    }

    private String value(Row row, int index) {
        if (index < 0) {
            return "";
        }
        Cell cell = row.getCell(index);
        if (cell == null) {
            return "";
        }
        return formatter.formatCellValue(cell).trim();
    }

    private BigDecimal parseDecimal(String text, int excelRow, String field) {
        if (text.isBlank()) {
            return null;
        }
        String cleaned = text.replace(",", "").replace("₹", "").replaceAll("\\s+", "");
        try {
            return new BigDecimal(cleaned);
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Row " + excelRow + ": " + field + " must be a number", exception);
        }
    }

    private Integer parseInteger(String text, int excelRow, String field) {
        BigDecimal number = parseDecimal(text, excelRow, field);
        if (number == null) {
            return null;
        }
        try {
            return number.intValueExact();
        } catch (ArithmeticException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Row " + excelRow + ": " + field + " must be a whole number", exception);
        }
    }

    private Category findCategory(String name, int excelRow) {
        if (name.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Row " + excelRow + ": Category is required");
        }
        return categoryRepository.findFirstByNameIgnoreCaseAndDeletedAtIsNull(name.trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Row " + excelRow + ": Unknown category “" + name.trim() + "”. Choose an existing category"));
    }

    private record HeaderMap(int rowIndex, Map<String, Integer> indexes) {
        int indexOf(String key) {
            return indexes.getOrDefault(key, -1);
        }
    }

    private record ImageFallbacks(Map<String, String> byProductId, Map<String, String> byProductName) {
    }
}
