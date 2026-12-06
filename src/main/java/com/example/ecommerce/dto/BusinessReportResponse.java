package com.example.ecommerce.dto;

import java.math.BigDecimal;
import java.util.List;

public record BusinessReportResponse(
        BigDecimal totalRevenue,
        List<CategorySalesResponse> categories) {
}
