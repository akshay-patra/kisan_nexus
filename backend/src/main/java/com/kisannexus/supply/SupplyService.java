package com.kisannexus.supply;

import com.kisannexus.authorization.DomainIdentityResolver;
import com.kisannexus.common.enums.InspectionStatus;
import com.kisannexus.common.enums.QualityGrade;
import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.common.enums.SupplyEvidenceStatus;
import com.kisannexus.common.enums.SupplyStatus;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.products.Product;
import com.kisannexus.products.ProductRepository;
import com.kisannexus.security.AuthenticatedPrincipal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
public class SupplyService {

    private final SupplyRepository supplyRepository;
    private final ProductRepository productRepository;
    private final DomainIdentityResolver domainIdentityResolver;

    public SupplyService(
            SupplyRepository supplyRepository,
            ProductRepository productRepository,
            DomainIdentityResolver domainIdentityResolver
    ) {
        this.supplyRepository = supplyRepository;
        this.productRepository = productRepository;
        this.domainIdentityResolver = domainIdentityResolver;
    }

    public record SupplyCreateRequest(
            @NotNull Long productId,
            @NotNull @DecimalMin("0.001") BigDecimal quantityAvailable,
            @NotNull QuantityUnit unit,
            @NotNull @DecimalMin("0.01") BigDecimal expectedPricePerUnit,
            @NotNull QualityGrade quality,
            String location,
            LocalDate availableFrom,
            LocalDate availableUntil
    ) {
    }

    public record SupplyUpdateRequest(
            @DecimalMin("0.001") BigDecimal quantityAvailable,
            @DecimalMin("0.01") BigDecimal expectedPricePerUnit,
            String location,
            LocalDate availableUntil
    ) {
    }

    public record FarmerSupplyResponse(
            Long id,
            Long farmerId,
            Long productId,
            String productName,
            BigDecimal quantityAvailable,
            BigDecimal quantityReserved,
            QuantityUnit unit,
            BigDecimal expectedPricePerUnit,
            QualityGrade quality,
            String location,
            LocalDate availableFrom,
            LocalDate availableUntil,
            SupplyStatus status
    ) {
    }

    public record PublicSupplySummary(
            Long id,
            Long productId,
            String productName,
            String productCategory,
            BigDecimal unreservedQuantity,
            QuantityUnit unit,
            BigDecimal expectedPricePerUnit,
            QualityGrade quality,
            String location,
            LocalDate availableFrom,
            SupplyStatus status
    ) {
    }

    @Transactional
    @PreAuthorize("hasAuthority('supply:create')")
    public FarmerSupplyResponse createSupply(AuthenticatedPrincipal principal, SupplyCreateRequest request) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new IllegalArgumentException("Product not found"));

        SupplyListing listing = new SupplyListing();
        listing.setFarmer(farmer);
        listing.setProduct(product);
        listing.setQuantityAvailable(request.quantityAvailable());
        listing.setQuantityReserved(BigDecimal.ZERO);
        listing.setUnit(request.unit());
        listing.setExpectedPricePerUnit(request.expectedPricePerUnit());
        listing.setQuality(request.quality());
        listing.setLocation(request.location() != null ? request.location().trim() : farmer.getFarmLocation());
        listing.setAvailableFrom(request.availableFrom() != null ? request.availableFrom() : LocalDate.now(ZoneId.of("Asia/Kolkata")));
        listing.setAvailableUntil(request.availableUntil());
        // Commented by agent, reason: Close legacy unverified supply bypass so listings always start as PENDING_VERIFICATION until authorized verification
        // listing.setStatus(SupplyStatus.AVAILABLE);
        // End commented by agent
        listing.setStatus(SupplyStatus.PENDING_VERIFICATION);
        listing.setVerificationStatus(SupplyEvidenceStatus.NOT_SUBMITTED);
        listing.setInspectionStatus(InspectionStatus.NOT_INSPECTED);
        listing = supplyRepository.save(listing);
        return toFarmerResponse(listing);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('supply:read:own')")
    public List<FarmerSupplyResponse> listMySupplies(AuthenticatedPrincipal principal) {
        domainIdentityResolver.requireActiveFarmer(principal);
        return supplyRepository.findByFarmerRoleAccountId(principal.roleAccountId()).stream()
                .map(this::toFarmerResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('supply:read:own')")
    public FarmerSupplyResponse getMySupply(AuthenticatedPrincipal principal, Long listingId) {
        domainIdentityResolver.requireActiveFarmer(principal);
        SupplyListing listing = supplyRepository.findByIdAndFarmerRoleAccountId(listingId, principal.roleAccountId())
                .orElseThrow(() -> new AccessDeniedException("Supply listing is not accessible"));
        return toFarmerResponse(listing);
    }

    @Transactional
    @PreAuthorize("hasAuthority('supply:update:own') and @supplyGuard.isOwner(#listingId, principal)")
    public FarmerSupplyResponse updateMySupply(
            AuthenticatedPrincipal principal,
            Long listingId,
            SupplyUpdateRequest request
    ) {
        domainIdentityResolver.requireActiveFarmer(principal);
        SupplyListing listing = supplyRepository.findByIdAndFarmerRoleAccountId(listingId, principal.roleAccountId())
                .orElseThrow(() -> new AccessDeniedException("Supply listing is not accessible"));

        boolean materialChange = false;
        if (request.quantityAvailable() != null) {
            if (request.quantityAvailable().compareTo(listing.getQuantityReserved()) < 0) {
                throw new IllegalArgumentException("Available quantity cannot be less than reserved quantity");
            }
            if (listing.getQuantityAvailable().compareTo(request.quantityAvailable()) != 0) {
                materialChange = true;
            }
            listing.setQuantityAvailable(request.quantityAvailable());
        }
        if (request.expectedPricePerUnit() != null) {
            if (listing.getExpectedPricePerUnit().compareTo(request.expectedPricePerUnit()) != 0) {
                if (listing.getQuantityReserved() != null && listing.getQuantityReserved().compareTo(BigDecimal.ZERO) > 0) {
                    throw new IllegalStateException("Cannot change price while supply has active reservations");
                }
                materialChange = true;
            }
            listing.setExpectedPricePerUnit(request.expectedPricePerUnit());
        }
        if (request.location() != null) {
            listing.setLocation(request.location().trim());
        }
        if (request.availableUntil() != null) {
            listing.setAvailableUntil(request.availableUntil());
        }
        if (materialChange && listing.getVerificationStatus() == SupplyEvidenceStatus.EVIDENCE_ACCEPTED) {
            listing.setVerificationStatus(SupplyEvidenceStatus.UNDER_REVIEW);
            listing.setVerifiedAt(null);
            listing.setEvidenceRemarks("Supply specifications updated; re-verification review pending.");
            if (listing.getStatus() == SupplyStatus.AVAILABLE || listing.getStatus() == SupplyStatus.PAUSED) {
                listing.setStatus(SupplyStatus.PENDING_VERIFICATION);
            }
        }
        return toFarmerResponse(supplyRepository.save(listing));
    }

    @Transactional
    @PreAuthorize("hasAuthority('supply:delete:own') and @supplyGuard.isOwner(#listingId, principal)")
    public void deleteMySupply(AuthenticatedPrincipal principal, Long listingId) {
        domainIdentityResolver.requireActiveFarmer(principal);
        SupplyListing listing = supplyRepository.findByIdAndFarmerRoleAccountId(listingId, principal.roleAccountId())
                .orElseThrow(() -> new AccessDeniedException("Supply listing is not accessible"));
        if (listing.getQuantityReserved() != null && listing.getQuantityReserved().compareTo(BigDecimal.ZERO) > 0) {
            throw new IllegalStateException("Cannot delete supply listing with active reservations");
        }
        supplyRepository.delete(listing);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('marketplace:browse')")
    public List<PublicSupplySummary> browsePublicMarketplace() {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        return supplyRepository.findByStatusIn(List.of(SupplyStatus.AVAILABLE, SupplyStatus.PARTIALLY_ALLOCATED))
                .stream()
                .filter(s -> isMarketplaceAvailable(s, today))
                .map(s -> new PublicSupplySummary(
                        s.getId(),
                        s.getProduct().getId(),
                        s.getProduct().getName(),
                        s.getProduct().getCategory(),
                        s.getUnreservedQuantity(),
                        s.getUnit(),
                        s.getExpectedPricePerUnit(),
                        s.getQuality(),
                        s.getLocation(),
                        s.getAvailableFrom(),
                        s.getStatus()
                ))
                .toList();
    }

    public static boolean isMarketplaceAvailable(SupplyListing listing, LocalDate today) {
        return listing.getStatus() != null
                && (listing.getStatus() == SupplyStatus.AVAILABLE
                    || listing.getStatus() == SupplyStatus.PARTIALLY_ALLOCATED)
                && listing.getVerificationStatus() == SupplyEvidenceStatus.EVIDENCE_ACCEPTED
                && listing.getInspectionStatus() != InspectionStatus.FAILED
                && listing.getUnreservedQuantity().compareTo(BigDecimal.ZERO) > 0
                && listing.getAvailableFrom() != null
                && !listing.getAvailableFrom().isAfter(today)
                && (listing.getAvailableUntil() == null || !listing.getAvailableUntil().isBefore(today))
                && Boolean.TRUE.equals(listing.getProduct().getActive())
                && listing.getFarmer().getRoleAccount().getRoleStatus()
                    == com.kisannexus.common.enums.RoleStatus.ACTIVE
                && listing.getFarmer().getRoleAccount().getUser().getIdentityStatus()
                    == com.kisannexus.common.enums.IdentityStatus.ACTIVE;
    }

    private FarmerSupplyResponse toFarmerResponse(SupplyListing s) {
        return new FarmerSupplyResponse(
                s.getId(),
                s.getFarmer().getId(),
                s.getProduct().getId(),
                s.getProduct().getName(),
                s.getQuantityAvailable(),
                s.getQuantityReserved(),
                s.getUnit(),
                s.getExpectedPricePerUnit(),
                s.getQuality(),
                s.getLocation(),
                s.getAvailableFrom(),
                s.getAvailableUntil(),
                s.getStatus()
        );
    }
}
