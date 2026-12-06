package com.example.ecommerce.service;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import org.springframework.stereotype.Service;

@Service
public class ShippingService {
    public static final BigDecimal NEAR_BY_PINCODE = new BigDecimal("60.00");
    public static final BigDecimal FAR_BY_PINCODE = new BigDecimal("100.00");
    private static final String PINCODE_PATTERN = "\\d{6}";

    public BigDecimal calculateCharge(String pincode) {
        if (pincode == null || !pincode.matches(PINCODE_PATTERN)) {
            throw new IllegalArgumentException("Enter a valid 6-digit Indian PIN code.");
        }
        char firstDigit = pincode.charAt(0);
        if (firstDigit >= '1' && firstDigit <= '5') return NEAR_BY_PINCODE;
        if (firstDigit >= '6' && firstDigit <= '9') return FAR_BY_PINCODE;
        throw new IllegalArgumentException("Enter a valid 6-digit Indian PIN code.");
    }

    public DeliveryWindow deliveryWindow() {
        LocalDate placedOn = LocalDate.now();
        return new DeliveryWindow(addWorkingDays(placedOn, 10), addWorkingDays(placedOn, 15));
    }

    private LocalDate addWorkingDays(LocalDate date, int workingDays) {
        LocalDate result = date;
        int added = 0;
        while (added < workingDays) {
            result = result.plusDays(1);
            if (result.getDayOfWeek() != DayOfWeek.SATURDAY
                    && result.getDayOfWeek() != DayOfWeek.SUNDAY) {
                added++;
            }
        }
        return result;
    }

    public record DeliveryWindow(LocalDate earliest, LocalDate latest) {
    }
}
