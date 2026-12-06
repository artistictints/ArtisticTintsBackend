package com.example.ecommerce.admincontrollers;

import com.example.ecommerce.adminservices.AdminOrderService;
import com.example.ecommerce.dto.AdminOrderOverviewResponse;
import com.example.ecommerce.dto.ApiErrorResponse;
import com.example.ecommerce.dto.PaymentReviewRequest;
import com.example.ecommerce.service.PaymentException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/orders")
public class AdminOrderController {
    private final AdminOrderService adminOrderService;

    public AdminOrderController(AdminOrderService adminOrderService) {
        this.adminOrderService = adminOrderService;
    }

    @GetMapping
    public AdminOrderOverviewResponse getOrders() {
        return adminOrderService.getOverview();
    }

    @PutMapping("/{id}/deliver")
    public ResponseEntity<Void> markDelivered(@PathVariable("id") Long id) {
        adminOrderService.markDelivered(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/close")
    public ResponseEntity<Void> closeOrder(@PathVariable("id") Long id) {
        adminOrderService.closeOrder(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/verify")
    public ResponseEntity<Void> verifyUpiPayment(
            @PathVariable("id") Long id,
            @RequestBody(required = false) PaymentReviewRequest request) {
        adminOrderService.approveUpiOrder(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/reject")
    public ResponseEntity<Void> rejectUpiPayment(
            @PathVariable("id") Long id,
            @RequestBody(required = false) PaymentReviewRequest request) {
        adminOrderService.rejectUpiOrder(id, request == null ? null : request.note());
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(PaymentException.class)
    public ResponseEntity<ApiErrorResponse> handlePaymentError(PaymentException exception) {
        return ResponseEntity.status(exception.getStatus())
                .body(new ApiErrorResponse(exception.getMessage()));
    }
}
