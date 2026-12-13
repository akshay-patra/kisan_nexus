package com.kisannexus.supply;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SupplyListingImageRepository extends JpaRepository<SupplyListingImage, Long> {

    List<SupplyListingImage> findByListingIdOrderBySortOrderAsc(Long listingId);

    Optional<SupplyListingImage> findByIdAndListingId(Long id, Long listingId);

    boolean existsByListingFarmerIdAndSha256Hash(Long farmerId, String sha256Hash);

    boolean existsByListingId(Long listingId);

    boolean existsByListingIdAndEvidenceSourceIgnoreCase(Long listingId, String evidenceSource);

    @Query("SELECT i.listing.id, COUNT(i) FROM SupplyListingImage i WHERE i.listing.id IN :listingIds GROUP BY i.listing.id")
    List<Object[]> countImagesByListingIds(@Param("listingIds") Collection<Long> listingIds);
}
