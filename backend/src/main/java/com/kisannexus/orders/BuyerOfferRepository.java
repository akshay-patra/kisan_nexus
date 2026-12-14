package com.kisannexus.orders;

import com.kisannexus.common.enums.OfferStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BuyerOfferRepository extends JpaRepository<BuyerOffer, Long> {

    @Query("""
        SELECT o
        FROM BuyerOffer o
        JOIN FETCH o.buyer b
        JOIN FETCH o.farmer f
        JOIN FETCH f.roleAccount fra
        JOIN FETCH fra.user fu
        JOIN FETCH o.supplyListing s
        JOIN FETCH s.product p
        LEFT JOIN FETCH o.requirement r
        WHERE o.farmer.id = :farmerId
        ORDER BY o.updatedAt DESC
        """)
    List<BuyerOffer> findByFarmerIdWithDetails(@Param("farmerId") Long farmerId);

    @Query("""
        SELECT o
        FROM BuyerOffer o
        JOIN FETCH o.buyer b
        JOIN FETCH o.farmer f
        JOIN FETCH f.roleAccount fra
        JOIN FETCH fra.user fu
        JOIN FETCH o.supplyListing s
        JOIN FETCH s.product p
        LEFT JOIN FETCH o.requirement r
        WHERE o.buyer.id = :buyerId
        ORDER BY o.updatedAt DESC
        """)
    List<BuyerOffer> findByBuyerIdWithDetails(@Param("buyerId") Long buyerId);

    Optional<BuyerOffer> findByIdAndFarmerId(Long id, Long farmerId);

    Optional<BuyerOffer> findByIdAndBuyerId(Long id, Long buyerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM BuyerOffer o WHERE o.id = :id AND o.farmer.id = :farmerId")
    Optional<BuyerOffer> findByIdAndFarmerIdForUpdate(@Param("id") Long id, @Param("farmerId") Long farmerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM BuyerOffer o WHERE o.id = :id AND o.buyer.id = :buyerId")
    Optional<BuyerOffer> findByIdAndBuyerIdForUpdate(@Param("id") Long id, @Param("buyerId") Long buyerId);

    @Query("""
        SELECT o
        FROM BuyerOffer o
        JOIN FETCH o.buyer b
        JOIN FETCH b.roleAccount bra
        JOIN FETCH bra.user bu
        JOIN FETCH o.farmer f
        JOIN FETCH f.roleAccount fra
        JOIN FETCH fra.user fu
        JOIN FETCH o.supplyListing s
        JOIN FETCH s.product p
        LEFT JOIN FETCH o.requirement r
        WHERE o.id = :id
        """)
    Optional<BuyerOffer> findByIdWithOrderCreationDetails(@Param("id") Long id);

    boolean existsByBuyerIdAndSupplyListingIdAndStatusIn(
            Long buyerId,
            Long supplyListingId,
            Collection<OfferStatus> statuses
    );
}
