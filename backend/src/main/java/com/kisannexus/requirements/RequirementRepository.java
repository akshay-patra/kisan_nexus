package com.kisannexus.requirements;

import com.kisannexus.common.enums.RequirementStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface RequirementRepository extends JpaRepository<BuyerRequirement, Long> {

    List<BuyerRequirement> findByBuyerId(Long buyerId);

    List<BuyerRequirement> findByProductId(Long productId);

    List<BuyerRequirement> findByProductIdAndStatus(Long productId, RequirementStatus status);

    @Query("""
        SELECT r
        FROM BuyerRequirement r
        JOIN FETCH r.product p
        JOIN FETCH r.buyer b
        WHERE r.status = :status
        ORDER BY r.requiredBy ASC, r.createdAt DESC
        """)
    List<BuyerRequirement> findOpenRequirementsWithProductAndBuyer(@Param("status") RequirementStatus status);
}
