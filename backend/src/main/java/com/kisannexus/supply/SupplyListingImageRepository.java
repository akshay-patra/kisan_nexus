package com.kisannexus.supply;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface SupplyListingImageRepository extends JpaRepository<SupplyListingImage, Long> {

    List<SupplyListingImage> findByListingIdOrderBySortOrderAsc(Long listingId);

    @Query("SELECT i.listing.id, COUNT(i) FROM SupplyListingImage i WHERE i.listing.id IN :listingIds GROUP BY i.listing.id")
    List<Object[]> countImagesByListingIds(@Param("listingIds") Collection<Long> listingIds);
}
