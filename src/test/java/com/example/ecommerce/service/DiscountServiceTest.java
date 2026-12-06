package com.example.ecommerce.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.ecommerce.dto.DiscountValidationResponse;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class DiscountServiceTest {
    private final DiscountService service =
            new DiscountService("ARTISTIC", new BigDecimal("50"), new BigDecimal("500"));

    @Test
    void noCodeMeansNoDiscount() {
        DiscountService.AppliedDiscount result = service.resolve(null, new BigDecimal("750.00"));

        assertNull(result.code());
        assertEquals(0, result.amount().compareTo(BigDecimal.ZERO));
    }

    @Test
    void validCodeGivesTheConfiguredAmountAtOrAboveTheMinimum() {
        DiscountService.AppliedDiscount result = service.resolve(" artistic ", new BigDecimal("500.00"));

        assertEquals("ARTISTIC", result.code());
        assertEquals(0, result.amount().compareTo(new BigDecimal("50.00")));
    }

    @Test
    void invalidCodeIsRejected() {
        PaymentException exception = assertThrows(PaymentException.class,
                () -> service.resolve("WRONG", new BigDecimal("750.00")));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
    }

    @Test
    void codeBelowTheMinimumSubtotalIsRejected() {
        PaymentException exception = assertThrows(PaymentException.class,
                () -> service.resolve("ARTISTIC", new BigDecimal("499.99")));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        assertTrue(exception.getMessage().contains("₹500"));
    }

    @Test
    void discountNeverExceedsTheSubtotal() {
        DiscountService smallSubtotalService =
                new DiscountService("ARTISTIC", new BigDecimal("600"), new BigDecimal("500"));

        DiscountService.AppliedDiscount result =
                smallSubtotalService.resolve("ARTISTIC", new BigDecimal("500.00"));

        assertEquals(0, result.amount().compareTo(new BigDecimal("500.00")));
    }

    @Test
    void validationReturnsASuccessPayloadForAValidCode() {
        DiscountValidationResponse response = service.validate("ARTISTIC", new BigDecimal("750.00"));

        assertTrue(response.valid());
        assertEquals("ARTISTIC", response.code());
        assertEquals(0, response.discountAmount().compareTo(new BigDecimal("50.00")));
        assertEquals(0, response.discountedSubtotal().compareTo(new BigDecimal("700.00")));
    }

    @Test
    void validationReturnsAnErrorPayloadWithoutThrowing() {
        DiscountValidationResponse response = service.validate("WRONG", new BigDecimal("750.00"));

        assertFalse(response.valid());
        assertEquals(0, response.discountAmount().compareTo(BigDecimal.ZERO));
        assertFalse(response.message().isBlank());
    }

    @Test
    void blankCodeValidationExplainsThatACodeIsRequired() {
        DiscountValidationResponse response = service.validate("  ", new BigDecimal("750.00"));

        assertFalse(response.valid());
        assertEquals("Enter a discount code.", response.message());
    }
}
