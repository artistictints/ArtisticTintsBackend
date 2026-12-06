package com.example.ecommerce.service;

import com.example.ecommerce.dto.DiscountValidationResponse;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class DiscountService {
    private final String code;
    private final BigDecimal amount;
    private final BigDecimal minimumSubtotal;

    public DiscountService(
            @Value("${app.discount.code:ARTISTIC}") String code,
            @Value("${app.discount.amount:50}") BigDecimal amount,
            @Value("${app.discount.min-subtotal:500}") BigDecimal minimumSubtotal) {
        this.code = normalizeCode(code);
        this.amount = normalizeMoney(amount);
        this.minimumSubtotal = normalizeMoney(minimumSubtotal);
    }

    /**
     * Resolves the discount for an order. A blank code means no discount was requested.
     * A supplied code must match the configured code and the subtotal must meet the minimum.
     */
    public AppliedDiscount resolve(String requestedCode, BigDecimal subtotal) {
        BigDecimal safeSubtotal = normalizeMoney(subtotal);
        if (requestedCode == null || requestedCode.isBlank()) {
            return AppliedDiscount.none();
        }

        String normalizedCode = normalizeCode(requestedCode);
        if (!normalizedCode.equals(code)) {
            throw new PaymentException(HttpStatus.BAD_REQUEST, "That discount code is not valid.");
        }
        if (safeSubtotal.compareTo(minimumSubtotal) < 0) {
            throw new PaymentException(HttpStatus.BAD_REQUEST,
                    "Use code " + code + " on orders of " + formatMoney(minimumSubtotal) + " or more.");
        }

        BigDecimal discount = amount.min(safeSubtotal).max(BigDecimal.ZERO);
        return new AppliedDiscount(code, discount);
    }

    /**
     * Validates a code for the checkout summary without failing the request.
     */
    public DiscountValidationResponse validate(String requestedCode, BigDecimal subtotal) {
        BigDecimal safeSubtotal = normalizeMoney(subtotal);
        if (requestedCode == null || requestedCode.isBlank()) {
            return new DiscountValidationResponse(false, null, BigDecimal.ZERO, minimumSubtotal,
                    safeSubtotal, "Enter a discount code.");
        }

        try {
            AppliedDiscount applied = resolve(requestedCode, safeSubtotal);
            BigDecimal discountedSubtotal = safeSubtotal.subtract(applied.amount()).max(BigDecimal.ZERO);
            return new DiscountValidationResponse(true, applied.code(), applied.amount(), minimumSubtotal,
                    discountedSubtotal, "Code applied. You save " + formatMoney(applied.amount()) + ".");
        } catch (PaymentException exception) {
            return new DiscountValidationResponse(false, normalizeCode(requestedCode), BigDecimal.ZERO,
                    minimumSubtotal, safeSubtotal, exception.getMessage());
        }
    }

    public String getCode() {
        return code;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getMinimumSubtotal() {
        return minimumSubtotal;
    }

    private static String normalizeCode(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private static BigDecimal normalizeMoney(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        return value.setScale(2, RoundingMode.HALF_UP).max(BigDecimal.ZERO);
    }

    private static String formatMoney(BigDecimal value) {
        return "₹" + value.setScale(0, RoundingMode.HALF_UP).toPlainString();
    }

    public record AppliedDiscount(String code, BigDecimal amount) {
        public static AppliedDiscount none() {
            return new AppliedDiscount(null, BigDecimal.ZERO);
        }
    }
}
