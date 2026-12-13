package com.kisannexus.orders;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface OrderIssueRepository extends JpaRepository<OrderIssue, Long> {

    @Query("""
        SELECT i
        FROM OrderIssue i
        JOIN FETCH i.order o
        JOIN FETCH i.reportedByUser u
        WHERE i.order.id = :orderId
        ORDER BY i.createdAt DESC
        """)
    List<OrderIssue> findByOrderIdWithDetails(@Param("orderId") Long orderId);

    @Query("""
        SELECT DISTINCT i
        FROM OrderIssue i
        JOIN FETCH i.order o
        JOIN o.items oi
        JOIN FETCH i.reportedByUser u
        WHERE oi.supplyListing.farmer.id = :farmerId
        ORDER BY i.createdAt DESC
        """)
    List<OrderIssue> findByFarmerIdWithDetails(@Param("farmerId") Long farmerId);

    @Query("""
        SELECT i
        FROM OrderIssue i
        JOIN FETCH i.order o
        JOIN FETCH i.reportedByUser u
        WHERE o.buyer.id = :buyerId
        ORDER BY i.createdAt DESC
        """)
    List<OrderIssue> findByBuyerIdWithDetails(@Param("buyerId") Long buyerId);
}
