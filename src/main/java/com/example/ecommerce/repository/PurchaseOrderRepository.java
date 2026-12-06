package com.example.ecommerce.repository;

import com.example.ecommerce.entity.FulfillmentStatus;
import com.example.ecommerce.entity.OrderStatus;
import com.example.ecommerce.entity.PaymentMethod;
import com.example.ecommerce.entity.PurchaseOrder;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {
    List<PurchaseOrder> findAllByUser_IdAndStatusOrderByCreatedAtDesc(Long userId, OrderStatus status);

    List<PurchaseOrder> findAllByUser_IdOrderByCreatedAtDesc(Long userId);

    List<PurchaseOrder> findAllByStatusOrderByCreatedAtDesc(OrderStatus status);

    @Query("select purchaseOrder from PurchaseOrder purchaseOrder "
            + "where purchaseOrder.status = :status "
            + "and (purchaseOrder.fulfillmentStatus = :fulfillmentStatus "
            + "or purchaseOrder.fulfillmentStatus is null) "
            + "order by purchaseOrder.createdAt desc")
    List<PurchaseOrder> findAllByStatusAndFulfillmentStatusOrderByCreatedAtDesc(
            @Param("status") OrderStatus status,
            @Param("fulfillmentStatus") FulfillmentStatus fulfillmentStatus);

    List<PurchaseOrder> findAllByStatusAndFulfillmentStatusInOrderByCreatedAtDesc(
            OrderStatus status, List<FulfillmentStatus> fulfillmentStatuses);

    List<PurchaseOrder> findAllByOrderByCreatedAtDesc();

    Optional<PurchaseOrder> findByIdAndStatus(Long id, OrderStatus status);

    Optional<PurchaseOrder> findByIdAndStatusAndPaymentMethod(
            Long id, OrderStatus status, PaymentMethod paymentMethod);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select purchaseOrder from PurchaseOrder purchaseOrder "
            + "where purchaseOrder.user.id = :userId "
            + "and purchaseOrder.razorpayOrderId = :razorpayOrderId "
            + "and purchaseOrder.status = :status")
    Optional<PurchaseOrder> findForUserByRazorpayOrderIdAndStatus(
            @Param("userId") Long userId,
            @Param("razorpayOrderId") String razorpayOrderId,
            @Param("status") OrderStatus status);

    void deleteByUser_Id(Long userId);
}
