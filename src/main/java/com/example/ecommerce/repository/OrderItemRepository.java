package com.example.ecommerce.repository;

import com.example.ecommerce.dto.CategorySalesResponse;
import com.example.ecommerce.entity.OrderItem;
import com.example.ecommerce.entity.OrderStatus;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    @EntityGraph(attributePaths = {"product", "product.images"})
    List<OrderItem> findAllByOrder_IdIn(List<Long> orderIds);

    @Query("""
            select new com.example.ecommerce.dto.CategorySalesResponse(
                coalesce(category.reportName, category.name),
                sum(item.quantity * item.unitPrice),
                sum(item.quantity)
            )
            from OrderItem item
            join item.order as purchaseOrder
            join item.product as product
            join product.category as category
            where purchaseOrder.status = :status
              and (:start is null or purchaseOrder.createdAt >= :start)
              and (:end is null or purchaseOrder.createdAt < :end)
            group by category.id, category.name, category.reportName
            order by coalesce(category.reportName, category.name)
            """)
    List<CategorySalesResponse> aggregateCategorySales(
            @Param("status") OrderStatus status,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    @Query("""
            select item.product.id as productId, coalesce(sum(item.quantity), 0) as unitsSold
            from OrderItem item
            join item.order as purchaseOrder
            where purchaseOrder.status = :status
            group by item.product.id
            """)
    List<ProductPopularityProjection> findProductPopularity(@Param("status") OrderStatus status);

    void deleteByOrder_User_Id(Long userId);
}
