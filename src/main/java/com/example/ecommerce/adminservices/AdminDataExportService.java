package com.example.ecommerce.adminservices;

import com.example.ecommerce.entity.CartItem;
import com.example.ecommerce.entity.Category;
import com.example.ecommerce.entity.OrderItem;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.entity.ProductImage;
import com.example.ecommerce.entity.PurchaseOrder;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.repository.CartItemRepository;
import com.example.ecommerce.repository.CategoryRepository;
import com.example.ecommerce.repository.OrderItemRepository;
import com.example.ecommerce.repository.ProductImageRepository;
import com.example.ecommerce.repository.ProductRepository;
import com.example.ecommerce.repository.PurchaseOrderRepository;
import com.example.ecommerce.repository.UserRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminDataExportService {
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final ProductImageRepository productImageRepository;
    private final CartItemRepository cartItemRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final OrderItemRepository orderItemRepository;

    public AdminDataExportService(UserRepository userRepository, CategoryRepository categoryRepository,
                                  ProductRepository productRepository,
                                  ProductImageRepository productImageRepository,
                                  CartItemRepository cartItemRepository,
                                  PurchaseOrderRepository purchaseOrderRepository,
                                  OrderItemRepository orderItemRepository) {
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.productImageRepository = productImageRepository;
        this.cartItemRepository = cartItemRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.orderItemRepository = orderItemRepository;
    }

    @Transactional(readOnly = true)
    public byte[] buildWorkbook() {
        try (Workbook workbook = new XSSFWorkbook()) {
            CellStyle headerStyle = headerStyle(workbook);

            writeSheet(workbook, headerStyle, "Users",
                    List.of("ID", "Username", "Email", "Role", "Created At", "Updated At"),
                    userRows());
            writeSheet(workbook, headerStyle, "Categories",
                    List.of("ID", "Name", "Report Name", "Archived", "Deleted At"),
                    categoryRows());
            writeSheet(workbook, headerStyle, "Products",
                    List.of("ID", "Name", "Description", "Price", "Stock", "Category", "Archived", "Deleted At"),
                    productRows());
            writeSheet(workbook, headerStyle, "Product Images",
                    List.of("ID", "Product ID", "Product Name", "Image URL"),
                    productImageRows());
            writeSheet(workbook, headerStyle, "Cart Items",
                    List.of("ID", "Username", "Product ID", "Product Name", "Quantity"),
                    cartItemRows());
            writeSheet(workbook, headerStyle, "Orders",
                    List.of("ID", "Username", "Razorpay Order ID", "Razorpay Payment ID", "Total",
                            "Currency", "Status", "Created At"),
                    orderRows());
            writeSheet(workbook, headerStyle, "Order Items",
                    List.of("ID", "Order ID", "Username", "Product ID", "Product Name", "Quantity",
                            "Unit Price", "Line Total", "Image URL"),
                    orderItemRows());

            try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                workbook.write(output);
                return output.toByteArray();
            }
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to generate the Excel export", exception);
        }
    }

    private CellStyle headerStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.LIGHT_BLUE.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return style;
    }

    private void writeSheet(Workbook workbook, CellStyle headerStyle, String name,
                            List<String> headers, List<List<Object>> rows) {
        Sheet sheet = workbook.createSheet(name);
        Row headerRow = sheet.createRow(0);
        for (int column = 0; column < headers.size(); column++) {
            Cell cell = headerRow.createCell(column);
            cell.setCellValue(headers.get(column));
            cell.setCellStyle(headerStyle);
            sheet.setColumnWidth(column, Math.min(12000, Math.max(2800, (headers.get(column).length() + 3) * 256)));
        }

        for (int index = 0; index < rows.size(); index++) {
            Row row = sheet.createRow(index + 1);
            List<Object> values = rows.get(index);
            for (int column = 0; column < values.size(); column++) {
                Cell cell = row.createCell(column);
                Object value = values.get(column);
                if (value instanceof Number number) {
                    cell.setCellValue(number.doubleValue());
                } else {
                    cell.setCellValue(value == null ? "" : value.toString());
                }
            }
        }

        sheet.createFreezePane(0, 1);
        if (!rows.isEmpty()) {
            sheet.setAutoFilter(new CellRangeAddress(0, rows.size(), 0, headers.size() - 1));
        }
    }

    private List<List<Object>> userRows() {
        return userRepository.findAll().stream()
                .map(user -> List.<Object>of(
                        user.getId(), user.getUsername(), user.getEmail(),
                        user.getRole(), text(user.getCreatedAt()), text(user.getUpdatedAt())))
                .toList();
    }

    private List<List<Object>> categoryRows() {
        return categoryRepository.findAll().stream()
                .map(category -> List.<Object>of(
                        category.getId(), category.getName(), text(category.getReportName()),
                        category.isDeleted(), text(category.getDeletedAt())))
                .toList();
    }

    private List<List<Object>> productRows() {
        return productRepository.findAll().stream()
                .map(product -> List.<Object>of(
                        product.getId(), product.getName(), product.getDescription(), product.getPrice(),
                        product.getStock(), categoryName(product), product.isDeleted(), text(product.getDeletedAt())))
                .toList();
    }

    private List<List<Object>> productImageRows() {
        return productImageRepository.findAll().stream()
                .map(image -> List.<Object>of(
                        image.getId(), image.getProduct().getId(), image.getProduct().getName(),
                        image.getImageUrl()))
                .toList();
    }

    private List<List<Object>> cartItemRows() {
        return cartItemRepository.findAll().stream()
                .map(item -> List.<Object>of(
                        item.getId(), item.getUser().getUsername(), item.getProduct().getId(),
                        item.getProduct().getName(), item.getQuantity()))
                .toList();
    }

    private List<List<Object>> orderRows() {
        return purchaseOrderRepository.findAll().stream()
                .map(order -> List.<Object>of(
                        order.getId(), order.getUser().getUsername(), order.getRazorpayOrderId(),
                        text(order.getRazorpayPaymentId()), order.getTotal(), order.getCurrency(),
                        order.getStatus(), text(order.getCreatedAt())))
                .toList();
    }

    private List<List<Object>> orderItemRows() {
        return orderItemRepository.findAll().stream()
                .map(item -> List.<Object>of(
                        item.getId(), item.getOrder().getId(), item.getOrder().getUser().getUsername(),
                        item.getProduct().getId(), item.getProduct().getName(), item.getQuantity(),
                        item.getUnitPrice(), lineTotal(item), firstImage(item.getProduct())))
                .toList();
    }

    private BigDecimal lineTotal(OrderItem item) {
        return item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
    }

    private String firstImage(Product product) {
        return product.getImages().stream()
                .map(ProductImage::getImageUrl)
                .findFirst()
                .orElse("");
    }

    private String categoryName(Product product) {
        Category category = product.getCategory();
        return category == null ? "" : category.getReportName() == null ? category.getName() : category.getReportName();
    }

    private String text(Object value) {
        return value == null ? "" : value.toString();
    }
}
