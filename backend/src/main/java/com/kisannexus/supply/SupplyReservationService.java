package com.kisannexus.supply;

import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.common.enums.SupplyStatus;
import com.kisannexus.common.util.UnitConverter;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Handles concurrency-safe supply stock reservation inside database transactions.
 */
@Service
public class SupplyReservationService {

    private static final List<SupplyStatus> RESERVABLE_STATUSES =
            List.of(SupplyStatus.AVAILABLE, SupplyStatus.PARTIALLY_ALLOCATED);

    private final SupplyRepository supplyRepository;

    public SupplyReservationService(SupplyRepository supplyRepository) {
        this.supplyRepository = supplyRepository;
    }

    /**
     * Atomically reserves supply quantity using a pessimistic row lock and conditional update check.
     */
    @Transactional
    @PreAuthorize("hasAnyAuthority('order:create', 'supply:update:own', 'aggregation:manage', 'aggregation:contribute')")
    public SupplyListing reserveSupply(Long supplyListingId, BigDecimal requestedQuantity, QuantityUnit requestedUnit) {
        if (requestedQuantity == null || requestedQuantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Requested reservation quantity must be positive");
        }

        SupplyListing listing = supplyRepository.findByIdForUpdate(supplyListingId)
                .orElseThrow(() -> new IllegalArgumentException("Supply listing not found"));

        if (!RESERVABLE_STATUSES.contains(listing.getStatus())) {
            throw new IllegalStateException("Supply listing is not available for reservation: " + listing.getStatus());
        }

        BigDecimal quantityInListingUnit = UnitConverter.convert(requestedQuantity, requestedUnit, listing.getUnit());

        int updated = supplyRepository.reserveQuantityIfAvailable(
                listing.getId(),
                quantityInListingUnit,
                RESERVABLE_STATUSES
        );
        if (updated == 0) {
            throw new IllegalStateException("Insufficient unreserved supply quantity available");
        }

        SupplyListing refreshed = supplyRepository.findById(listing.getId()).orElseThrow();
        if (refreshed.getUnreservedQuantity().compareTo(BigDecimal.ZERO) == 0) {
            refreshed.setStatus(SupplyStatus.RESERVED);
        } else {
            refreshed.setStatus(SupplyStatus.PARTIALLY_ALLOCATED);
        }
        return supplyRepository.save(refreshed);
    }

    @Transactional
    @PreAuthorize("hasAnyAuthority('order:cancel:own', 'order:status:farmer', 'order:status:fpo', 'admin:orders:manage')")
    public void releaseSupply(Long supplyListingId, BigDecimal requestedQuantity, QuantityUnit requestedUnit) {
        if (requestedQuantity == null || requestedQuantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Released reservation quantity must be positive");
        }

        SupplyListing listing = supplyRepository.findByIdForUpdate(supplyListingId)
                .orElseThrow(() -> new IllegalArgumentException("Supply listing not found"));
        BigDecimal quantityInListingUnit = UnitConverter.convert(requestedQuantity, requestedUnit, listing.getUnit());
        BigDecimal reservedQuantity = listing.getQuantityReserved() == null
                ? BigDecimal.ZERO
                : listing.getQuantityReserved();
        if (reservedQuantity.compareTo(quantityInListingUnit) < 0) {
            throw new IllegalStateException("Cannot release more supply than is currently reserved");
        }

        BigDecimal remainingReserved = reservedQuantity.subtract(quantityInListingUnit);
        listing.setQuantityReserved(remainingReserved);
        if (listing.getStatus() == SupplyStatus.RESERVED || listing.getStatus() == SupplyStatus.PARTIALLY_ALLOCATED) {
            listing.setStatus(remainingReserved.compareTo(BigDecimal.ZERO) == 0
                    ? SupplyStatus.AVAILABLE
                    : SupplyStatus.PARTIALLY_ALLOCATED);
        }
        supplyRepository.save(listing);
    }
}
