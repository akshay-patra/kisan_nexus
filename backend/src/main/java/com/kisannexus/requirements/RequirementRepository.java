package com.kisannexus.requirements;

import com.kisannexus.common.enums.RequirementStatus;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RequirementRepository extends JpaRepository<BuyerRequirement, Long> {

    List<BuyerRequirement> findByBuyerId(Long buyerId);

    List<BuyerRequirement> findByBuyerRoleAccountId(Long roleAccountId);

    Optional<BuyerRequirement> findByIdAndBuyerRoleAccountId(Long id, Long roleAccountId);

    boolean existsByIdAndBuyerRoleAccountId(Long id, Long roleAccountId);

    List<BuyerRequirement> findByStatus(RequirementStatus status);

    List<BuyerRequirement> findByStatusIn(Collection<RequirementStatus> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM BuyerRequirement r WHERE r.id = :id")
    Optional<BuyerRequirement> findByIdForUpdate(@Param("id") Long id);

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

    @Query("""
        SELECT r
        FROM BuyerRequirement r
        JOIN FETCH r.product p
        JOIN FETCH r.buyer b
        JOIN FETCH b.roleAccount ra
        JOIN FETCH ra.user u
        ORDER BY r.requiredBy ASC, r.createdAt DESC
        """)
    List<BuyerRequirement> findAllWithProductAndBuyer();
}
