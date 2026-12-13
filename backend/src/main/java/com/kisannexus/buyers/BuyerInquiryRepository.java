package com.kisannexus.buyers;

import com.kisannexus.common.enums.InquiryStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BuyerInquiryRepository extends JpaRepository<BuyerInquiry, Long> {

    @Query("""
        SELECT i
        FROM BuyerInquiry i
        JOIN FETCH i.buyer b
        JOIN FETCH i.supplyListing s
        JOIN FETCH s.product p
        LEFT JOIN FETCH i.requirement r
        WHERE i.farmer.id = :farmerId
        ORDER BY i.updatedAt DESC
        """)
    List<BuyerInquiry> findByFarmerIdWithDetails(@Param("farmerId") Long farmerId);

    @Query("""
        SELECT i
        FROM BuyerInquiry i
        JOIN FETCH i.farmer f
        JOIN FETCH f.roleAccount fra
        JOIN FETCH fra.user u
        JOIN FETCH i.supplyListing s
        JOIN FETCH s.product p
        LEFT JOIN FETCH i.requirement r
        WHERE i.buyer.id = :buyerId
        ORDER BY i.updatedAt DESC
        """)
    List<BuyerInquiry> findByBuyerIdWithDetails(@Param("buyerId") Long buyerId);

    @Query("""
        SELECT i
        FROM BuyerInquiry i
        JOIN FETCH i.buyer b
        JOIN FETCH i.farmer f
        JOIN FETCH f.roleAccount fra
        JOIN FETCH fra.user fu
        JOIN FETCH i.supplyListing s
        JOIN FETCH s.product p
        JOIN FETCH i.requirement r
        WHERE i.buyer.id = :buyerId
          AND i.requirement.id = :requirementId
        ORDER BY i.createdAt DESC
        """)
    List<BuyerInquiry> findByBuyerIdAndRequirementIdWithDetails(
            @Param("buyerId") Long buyerId,
            @Param("requirementId") Long requirementId
    );

    Optional<BuyerInquiry> findByIdAndFarmerId(Long id, Long farmerId);

    Optional<BuyerInquiry> findByIdAndBuyerId(Long id, Long buyerId);

    boolean existsByFarmerIdAndBuyerIdAndSupplyListingIdAndRequirementIsNullAndStatusIn(
            Long farmerId,
            Long buyerId,
            Long supplyListingId,
            Collection<InquiryStatus> statuses
    );

    boolean existsByFarmerIdAndBuyerIdAndSupplyListingIdAndRequirementIdAndStatusIn(
            Long farmerId,
            Long buyerId,
            Long supplyListingId,
            Long requirementId,
            Collection<InquiryStatus> statuses
    );

    boolean existsByBuyerIdAndRequirementIdAndStatusIn(
            Long buyerId,
            Long requirementId,
            Collection<InquiryStatus> statuses
    );
}
