package com.example.ecommerce.adminservices;

import com.example.ecommerce.dto.BusinessReportResponse;
import com.example.ecommerce.dto.CategorySalesResponse;
import com.example.ecommerce.entity.OrderStatus;
import com.example.ecommerce.repository.OrderItemRepository;
import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Year;
import java.time.YearMonth;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminReportService {
    private final OrderItemRepository orderItemRepository;

    public AdminReportService(OrderItemRepository orderItemRepository) {
        this.orderItemRepository = orderItemRepository;
    }

    @Transactional(readOnly = true)
    public BusinessReportResponse daily(LocalDate date) {
        return report(date.atStartOfDay(), date.plusDays(1).atStartOfDay());
    }

    @Transactional(readOnly = true)
    public BusinessReportResponse monthly(String month, Integer year) {
        YearMonth period = parseMonth(month, year);
        return report(period.atDay(1).atStartOfDay(), period.plusMonths(1).atDay(1).atStartOfDay());
    }

    @Transactional(readOnly = true)
    public BusinessReportResponse yearly(int year) {
        validateYear(year);
        Year period = Year.of(year);
        return report(period.atDay(1).atStartOfDay(), period.plusYears(1).atDay(1).atStartOfDay());
    }

    @Transactional(readOnly = true)
    public BusinessReportResponse overall() {
        return report(null, null);
    }

    private BusinessReportResponse report(LocalDateTime start, LocalDateTime end) {
        List<CategorySalesResponse> categories = orderItemRepository.aggregateCategorySales(
                OrderStatus.SUCCESS, start, end);
        BigDecimal totalRevenue = categories.stream()
                .map(row -> row.totalRevenue() == null ? BigDecimal.ZERO : row.totalRevenue())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new BusinessReportResponse(totalRevenue, categories);
    }

    private YearMonth parseMonth(String month, Integer year) {
        if (month == null || month.isBlank()) {
            throw badRequest("Month is required");
        }
        String value = month.trim();
        if (value.matches("\\d{4}-\\d{1,2}")) {
            String[] parts = value.split("-", -1);
            int parsedYear = Integer.parseInt(parts[0]);
            int parsedMonth = Integer.parseInt(parts[1]);
            if (year != null && year != parsedYear) {
                throw badRequest("Year does not match the selected month");
            }
            return yearMonth(parsedYear, parsedMonth);
        }
        if (value.matches("\\d{1,2}")) {
            if (year == null) {
                throw badRequest("Year is required");
            }
            return yearMonth(year, Integer.parseInt(value));
        }
        throw badRequest("Month must be YYYY-MM or a month number with a year");
    }

    private YearMonth yearMonth(int year, int month) {
        validateYear(year);
        try {
            return YearMonth.of(year, month);
        } catch (DateTimeException exception) {
            throw badRequest("Month must be between 1 and 12");
        }
    }

    private void validateYear(int year) {
        if (year < 1 || year > 9999) {
            throw badRequest("Year must be between 1 and 9999");
        }
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
