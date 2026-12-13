package com.kisannexus.buyers;

import com.kisannexus.authorization.DomainIdentityResolver;
import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.enums.InspectionStatus;
import com.kisannexus.common.enums.RoleStatus;
import com.kisannexus.common.enums.SupplyStatus;
import com.kisannexus.common.enums.VerificationStatus;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.supply.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class BuyerMarketplaceService {

    private static final ZoneId MARKET_ZONE = ZoneId.of("Asia/Kolkata");
    private static final List<SupplyStatus> ACTIVE_STATUSES =
            List.of(SupplyStatus.AVAILABLE, SupplyStatus.PARTIALLY_ALLOCATED);

    private final DomainIdentityResolver identityResolver;
    private final SupplyRepository supplyRepository;
    private final SupplyListingImageRepository imageRepository;
    private final LocationEvidenceRepository locationEvidenceRepository;
    private final QualityInspectionRepository inspectionRepository;
    private final BuyerSavedSupplyRepository savedSupplyRepository;

    public BuyerMarketplaceService(
            DomainIdentityResolver identityResolver,
            SupplyRepository supplyRepository,
            SupplyListingImageRepository imageRepository,
            LocationEvidenceRepository locationEvidenceRepository,
            QualityInspectionRepository inspectionRepository,
            BuyerSavedSupplyRepository savedSupplyRepository
    ) {
        this.identityResolver = identityResolver;
        this.supplyRepository = supplyRepository;
        this.imageRepository = imageRepository;
        this.locationEvidenceRepository = locationEvidenceRepository;
        this.inspectionRepository = inspectionRepository;
        this.savedSupplyRepository = savedSupplyRepository;
    }

    public record SupplyCard(
            Long id,
            Long productId,
            String productName,
            String category,
            String variety,
            String description,
            String packagingDetails,
            BigDecimal availableQuantity,
            String unit,
            BigDecimal askingPricePerUnit,
            String currency,
            String quality,
            String approximateLocation,
            String district,
            String state,
            LocalDate harvestDate,
            LocalDate availableFrom,
            LocalDate availableUntil,
            String status,
            Long supplierId,
            String supplierName,
            String supplierType,
            String supplierVerificationStatus,
            boolean farmerAccountVerified,
            boolean captureEvidenceRecorded,
            boolean locationEvidenceRecorded,
            boolean physicallyInspected,
            String evidenceStatus,
            boolean hasImage,
            boolean available
    ) {
    }

    public record MarketplacePage(
            List<SupplyCard> content,
            int page,
            int size,
            long totalElements,
            int totalPages,
            boolean last
    ) {
    }

    public record SupplierCard(
            Long id,
            String name,
            String supplierType,
            String approximateLocation,
            String verificationStatus,
            long availableListingCount,
            List<String> availableCrops
    ) {
    }

    public record SupplierPage(
            List<SupplierCard> content,
            int page,
            int size,
            long totalElements,
            int totalPages,
            boolean last
    ) {
    }

    @Transactional(readOnly = true)
    public MarketplacePage search(
            String q,
            String category,
            String variety,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            BigDecimal minQuantity,
            BigDecimal maxQuantity,
            String district,
            String state,
            LocalDate harvestFrom,
            LocalDate harvestTo,
            LocalDate availableFrom,
            LocalDate availableTo,
            Boolean cameraEvidence,
            Boolean locationEvidence,
            Boolean physicallyInspected,
            Boolean farmerVerified,
            Boolean evidenceAccepted,
            Long supplierId,
            Pageable pageable
    ) {
        LocalDate today = LocalDate.now(MARKET_ZONE);
        Page<SupplyListing> result = supplyRepository.searchMarketplace(
                ACTIVE_STATUSES, today, clean(q), clean(category), clean(variety),
                minPrice, maxPrice, minQuantity, maxQuantity, clean(district), clean(state),
                harvestFrom, harvestTo, availableFrom, availableTo,
                cameraEvidence, locationEvidence, physicallyInspected, farmerVerified,
                evidenceAccepted,
                supplierId, RoleStatus.ACTIVE, IdentityStatus.ACTIVE,
                InspectionStatus.PASSED, VerificationStatus.VERIFIED,
                com.kisannexus.common.enums.SupplyEvidenceStatus.EVIDENCE_ACCEPTED, pageable
        );
        return new MarketplacePage(
                result.getContent().stream().map(s -> toCard(s, today)).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages(), result.isLast()
        );
    }

    @Transactional(readOnly = true)
    public List<String> categories() {
        return supplyRepository.findMarketplaceCategories(
                ACTIVE_STATUSES, LocalDate.now(MARKET_ZONE), RoleStatus.ACTIVE, IdentityStatus.ACTIVE
        );
    }

    @Transactional(readOnly = true)
    public SupplierPage suppliers(
            String q,
            String district,
            String state,
            String crop,
            boolean verifiedOnly,
            Pageable pageable
    ) {
        LocalDate today = LocalDate.now(MARKET_ZONE);
        Page<Object[]> result = supplyRepository.findMarketplaceSuppliers(
                ACTIVE_STATUSES, today, RoleStatus.ACTIVE, IdentityStatus.ACTIVE,
                clean(q), clean(district), clean(state), clean(crop), verifiedOnly,
                VerificationStatus.VERIFIED, pageable
        );
        List<Long> farmerIds = result.getContent().stream().map(row -> (Long) row[0]).toList();
        Map<Long, List<String>> cropsByFarmer = new HashMap<>();
        if (!farmerIds.isEmpty()) {
            for (Object[] row : supplyRepository.findMarketplaceCropsByFarmerIds(
                    farmerIds, ACTIVE_STATUSES, today, RoleStatus.ACTIVE, IdentityStatus.ACTIVE)) {
                cropsByFarmer.computeIfAbsent((Long) row[0], ignored -> new ArrayList<>()).add((String) row[1]);
            }
        }
        List<SupplierCard> cards = result.getContent().stream().map(row -> {
            Long id = (Long) row[0];
            String districtName = clean((String) row[2]);
            String stateName = clean((String) row[3]);
            String approximateLocation = districtName != null && stateName != null
                    ? districtName + ", " + stateName
                    : (districtName != null ? districtName : stateName);
            return new SupplierCard(
                    id,
                    (String) row[1],
                    "FARMER",
                    approximateLocation,
                    row[4].toString(),
                    (Long) row[5],
                    cropsByFarmer.getOrDefault(id, List.of())
            );
        }).toList();
        return new SupplierPage(
                cards, result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages(), result.isLast()
        );
    }

    @Transactional(readOnly = true)
    public SupplyCard detail(Long listingId) {
        LocalDate today = LocalDate.now(MARKET_ZONE);
        SupplyListing listing = supplyRepository.findMarketplaceListingById(
                        listingId, ACTIVE_STATUSES, today, RoleStatus.ACTIVE, IdentityStatus.ACTIVE)
                .orElseThrow(() -> new IllegalArgumentException("Available supply listing not found"));
        return toCard(listing, today);
    }

    @Transactional(readOnly = true)
    public List<SupplyCard> saved(AuthenticatedPrincipal principal) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        LocalDate today = LocalDate.now(MARKET_ZONE);
        return savedSupplyRepository.findByBuyerIdOrderByCreatedAtDesc(buyer.getId()).stream()
                .map(saved -> toCard(saved.getSupplyListing(), today))
                .toList();
    }

    @Transactional
    public SupplyCard save(AuthenticatedPrincipal principal, Long listingId) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        LocalDate today = LocalDate.now(MARKET_ZONE);
        SupplyListing listing = supplyRepository.findMarketplaceListingById(
                        listingId, ACTIVE_STATUSES, today, RoleStatus.ACTIVE, IdentityStatus.ACTIVE)
                .orElseThrow(() -> new IllegalArgumentException("Available supply listing not found"));
        if (!savedSupplyRepository.existsByBuyerIdAndSupplyListingId(buyer.getId(), listingId)) {
            BuyerSavedSupply saved = new BuyerSavedSupply();
            saved.setBuyer(buyer);
            saved.setSupplyListing(listing);
            savedSupplyRepository.save(saved);
        }
        return toCard(listing, today);
    }

    @Transactional
    public void removeSaved(AuthenticatedPrincipal principal, Long listingId) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        savedSupplyRepository.deleteByBuyerIdAndSupplyListingId(buyer.getId(), listingId);
    }

    private SupplyCard toCard(SupplyListing listing, LocalDate today) {
        Farmer farmer = listing.getFarmer();
        String variety = clean(listing.getCropVariety());
        if (variety == null) {
            variety = clean(listing.getProduct().getVariety());
        }
        String description = clean(listing.getDescription());
        if (description == null) {
            description = clean(listing.getProduct().getDescription());
        }
        String district = clean(farmer.getDistrict());
        String state = clean(farmer.getState());
        String approximateLocation = district != null && state != null
                ? district + ", " + state
                : (district != null ? district : state);
        boolean active = ACTIVE_STATUSES.contains(listing.getStatus())
                && listing.getUnreservedQuantity().compareTo(BigDecimal.ZERO) > 0
                && !listing.getAvailableFrom().isAfter(today)
                && (listing.getAvailableUntil() == null || !listing.getAvailableUntil().isBefore(today))
                && Boolean.TRUE.equals(listing.getProduct().getActive());
        return new SupplyCard(
                listing.getId(),
                listing.getProduct().getId(),
                listing.getProduct().getName(),
                listing.getProduct().getCategory(),
                variety,
                description,
                clean(listing.getPackagingDetails()),
                listing.getUnreservedQuantity(),
                listing.getUnit().name(),
                listing.getExpectedPricePerUnit(),
                listing.getCurrency(),
                listing.getQuality().name(),
                approximateLocation,
                district,
                state,
                listing.getHarvestDate(),
                listing.getAvailableFrom(),
                listing.getAvailableUntil(),
                listing.getStatus().name(),
                farmer.getId(),
                farmer.getRoleAccount().getUser().getFullName(),
                "FARMER",
                farmer.getVerificationStatus().name(),
                farmer.getVerificationStatus() == VerificationStatus.VERIFIED,
                imageRepository.existsByListingIdAndEvidenceSourceIgnoreCase(listing.getId(), "CAMERA_CAPTURE"),
                locationEvidenceRepository.existsBySupplyListingId(listing.getId()),
                inspectionRepository.existsBySupplyListingIdAndInspectionStatus(listing.getId(), InspectionStatus.PASSED),
                listing.getVerificationStatus().name(),
                imageRepository.existsByListingId(listing.getId()),
                active
        );
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

}
