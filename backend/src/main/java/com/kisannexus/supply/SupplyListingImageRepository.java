package com.kisannexus.supply;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupplyListingImageRepository extends JpaRepository<SupplyListingImage, Long> {

    List<SupplyListingImage> findByListingIdOrderBySortOrderAsc(Long listingId);
}
