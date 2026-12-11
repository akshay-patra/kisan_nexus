package com.kisannexus.orders;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    List<OrderItem> findByOrderId(Long orderId);

    @Query("""
        SELECT oi
        FROM OrderItem oi
        JOIN FETCH oi.order o
        JOIN FETCH o.buyer b
        JOIN FETCH oi.supplyListing s
        JOIN FETCH s.product
        WHERE s.farmer.id = :farmerId
        ORDER BY o.placedAt DESC, oi.id DESC
        """)
    List<OrderItem> findFarmerOrderItems(@Param("farmerId") Long farmerId);
}
