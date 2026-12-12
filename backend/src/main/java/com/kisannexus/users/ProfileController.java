package com.kisannexus.users;

import com.kisannexus.authorization.DomainIdentityResolver;
import com.kisannexus.buyers.Buyer;
import com.kisannexus.buyers.BuyerRepository;
import com.kisannexus.common.enums.FarmingType;
import com.kisannexus.common.enums.VerificationStatus;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.FarmerRepository;
import com.kisannexus.security.AuthenticatedPrincipal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api")
public class ProfileController {

    private final DomainIdentityResolver domainIdentityResolver;
    private final FarmerRepository farmerRepository;
    private final BuyerRepository buyerRepository;

    public ProfileController(
            DomainIdentityResolver domainIdentityResolver,
            FarmerRepository farmerRepository,
            BuyerRepository buyerRepository
    ) {
        this.domainIdentityResolver = domainIdentityResolver;
        this.farmerRepository = farmerRepository;
        this.buyerRepository = buyerRepository;
    }

    public record FarmerProfileResponse(
            Long farmerId,
            Long roleAccountId,
            String fullName,
            String farmLocation,
            BigDecimal farmSize,
            String farmSizeUnit,
            FarmingType farmingType,
            VerificationStatus verificationStatus
    ) {
    }

    public record FarmerProfileUpdateRequest(
            @Size(max = 500, message = "Farm location must not exceed 500 characters")
            String farmLocation,
            @DecimalMin(value = "0.01", message = "Farm size must be positive")
            BigDecimal farmSize,
            @Size(max = 20, message = "Farm size unit must not exceed 20 characters")
            String farmSizeUnit,
            FarmingType farmingType
    ) {
    }

    public record BuyerProfileResponse(
            Long buyerId,
            Long roleAccountId,
            String name,
            String organizationName,
            String deliveryLocation,
            String billingAddress,
            VerificationStatus verificationStatus
    ) {
    }

    public record BuyerProfileUpdateRequest(
            @Size(max = 150, message = "Organization name must not exceed 150 characters")
            String organizationName,
            @Size(max = 500, message = "Delivery location must not exceed 500 characters")
            String deliveryLocation,
            @Size(max = 500, message = "Billing address must not exceed 500 characters")
            String billingAddress
    ) {
    }

    @GetMapping("/farmer/profile")
    @PreAuthorize("hasAuthority('farmer:profile:read')")
    @Transactional(readOnly = true)
    public ResponseEntity<FarmerProfileResponse> getFarmerProfile(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        return ResponseEntity.ok(toFarmerResponse(farmer));
    }

    @PutMapping("/farmer/profile")
    @PreAuthorize("hasAuthority('farmer:profile:update')")
    @Transactional
    public ResponseEntity<FarmerProfileResponse> updateFarmerProfile(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody FarmerProfileUpdateRequest request
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        if (request.farmLocation() != null) {
            farmer.setFarmLocation(request.farmLocation().trim());
        }
        if (request.farmSize() != null) {
            farmer.setFarmSize(request.farmSize());
        }
        if (request.farmSizeUnit() != null && !request.farmSizeUnit().isBlank()) {
            farmer.setFarmSizeUnit(request.farmSizeUnit().trim());
        }
        if (request.farmingType() != null) {
            farmer.setFarmingType(request.farmingType());
        }
        farmer = farmerRepository.save(farmer);
        return ResponseEntity.ok(toFarmerResponse(farmer));
    }

    @GetMapping("/buyer/profile")
    @PreAuthorize("hasAuthority('buyer:profile:read')")
    @Transactional(readOnly = true)
    public ResponseEntity<BuyerProfileResponse> getBuyerProfile(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        Buyer buyer = domainIdentityResolver.requireActiveBuyer(principal);
        return ResponseEntity.ok(toBuyerResponse(buyer));
    }

    @PutMapping("/buyer/profile")
    @PreAuthorize("hasAuthority('buyer:profile:update')")
    @Transactional
    public ResponseEntity<BuyerProfileResponse> updateBuyerProfile(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody BuyerProfileUpdateRequest request
    ) {
        Buyer buyer = domainIdentityResolver.requireActiveBuyer(principal);
        if (request.organizationName() != null) {
            buyer.setOrganizationName(request.organizationName().trim());
        }
        if (request.deliveryLocation() != null) {
            buyer.setDeliveryLocation(request.deliveryLocation().trim());
        }
        if (request.billingAddress() != null) {
            buyer.setBillingAddress(request.billingAddress().trim());
        }
        buyer = buyerRepository.save(buyer);
        return ResponseEntity.ok(toBuyerResponse(buyer));
    }

    private FarmerProfileResponse toFarmerResponse(Farmer f) {
        return new FarmerProfileResponse(
                f.getId(),
                f.getRoleAccount().getId(),
                f.getRoleAccount().getUser().getFullName(),
                f.getFarmLocation(),
                f.getFarmSize(),
                f.getFarmSizeUnit(),
                f.getFarmingType(),
                f.getVerificationStatus()
        );
    }

    private BuyerProfileResponse toBuyerResponse(Buyer b) {
        return new BuyerProfileResponse(
                b.getId(),
                b.getRoleAccount().getId(),
                b.getName(),
                b.getOrganizationName(),
                b.getDeliveryLocation(),
                b.getBillingAddress(),
                b.getVerificationStatus()
        );
    }
}
