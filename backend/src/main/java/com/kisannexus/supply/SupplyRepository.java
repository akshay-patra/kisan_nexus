package com.kisannexus.supply;

import com.kisannexus.common.enums.SupplyStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SupplyRepository extends JpaRepository<SupplyListing, Long> {

    List<SupplyListing> findByFarmerId(Long farmerId);

    @Query("SELECT s FROM SupplyListing s JOIN FETCH s.product WHERE s.farmer.id = :farmerId ORDER BY s.createdAt DESC, s.id DESC")
    List<SupplyListing> findWithProductByFarmerIdOrderByCreatedAtDesc(@Param("farmerId") Long farmerId);

    List<SupplyListing> findByFarmerRoleAccountId(Long roleAccountId);

    Optional<SupplyListing> findByIdAndFarmerRoleAccountId(Long id, Long roleAccountId);

    boolean existsByIdAndFarmerRoleAccountId(Long id, Long roleAccountId);

    List<SupplyListing> findByStatusIn(Collection<SupplyStatus> statuses);

    List<SupplyListing> findByProductIdAndStatus(Long productId,
                                                 SupplyStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM SupplyListing s WHERE s.id = :id")
    Optional<SupplyListing> findByIdForUpdate(@Param("id") Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        UPDATE SupplyListing s
        SET s.quantityReserved = s.quantityReserved + :quantity
        WHERE s.id = :id
          AND (s.quantityAvailable - s.quantityReserved) >= :quantity
          AND s.status IN :allowedStatuses
        """)
    int reserveQuantityIfAvailable(
            @Param("id") Long id,
            @Param("quantity") BigDecimal quantity,
            @Param("allowedStatuses") Collection<SupplyStatus> allowedStatuses
    );
}