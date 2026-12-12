package com.kisannexus.orders;

import com.kisannexus.common.enums.OfferStatus;
import org.springframework.data.jpa.repository.JpaRepository;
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

    boolean existsByBuyerIdAndSupplyListingIdAndStatusIn(
            Long buyerId,
            Long supplyListingId,
            Collection<OfferStatus> statuses
    );
}
