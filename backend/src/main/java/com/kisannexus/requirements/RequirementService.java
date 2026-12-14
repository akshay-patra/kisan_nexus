package com.kisannexus.requirements;

import com.kisannexus.authorization.DomainIdentityResolver;
import com.kisannexus.buyers.Buyer;
import com.kisannexus.common.enums.QualityGrade;
import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.common.enums.RequirementStatus;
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
public class RequirementService {

    private final RequirementRepository requirementRepository;
    private final ProductRepository productRepository;
    private final DomainIdentityResolver domainIdentityResolver;

    public RequirementService(
            RequirementRepository requirementRepository,
            ProductRepository productRepository,
            DomainIdentityResolver domainIdentityResolver
    ) {
        this.requirementRepository = requirementRepository;
        this.productRepository = productRepository;
        this.domainIdentityResolver = domainIdentityResolver;
    }

    public record RequirementCreateRequest(
            @NotNull Long productId,
            @NotNull @DecimalMin("0.001") BigDecimal requestedQuantity,
            @NotNull QuantityUnit unit,
            BigDecimal targetPricePerUnit,
            @NotNull QualityGrade minQuality,
            QualityGrade maxQuality,
            String deliveryLocation,
            @NotNull LocalDate requiredBy,
            String deliveryWindow,
            String varietyPreference,
            String packagingRequirements,
            String deliveryOrPickupMode,
            LocalDate expiresAt,
            String currency
    ) {
        public RequirementCreateRequest(
                Long productId,
                BigDecimal requestedQuantity,
                QuantityUnit unit,
                BigDecimal targetPricePerUnit,
                QualityGrade minQuality,
                QualityGrade maxQuality,
                String deliveryLocation,
                LocalDate requiredBy,
                String deliveryWindow
        ) {
            this(productId, requestedQuantity, unit, targetPricePerUnit, minQuality, maxQuality,
                    deliveryLocation, requiredBy, deliveryWindow, null, null, null, null, null);
        }
    }

    public record RequirementUpdateRequest(
            @DecimalMin("0.001") BigDecimal requestedQuantity,
            BigDecimal targetPricePerUnit,
            String deliveryLocation,
            LocalDate requiredBy,
            String varietyPreference,
            String packagingRequirements,
            String deliveryOrPickupMode,
            LocalDate expiresAt,
            String currency
    ) {
        public RequirementUpdateRequest(
                BigDecimal requestedQuantity,
                BigDecimal targetPricePerUnit,
                String deliveryLocation,
                LocalDate requiredBy
        ) {
            this(requestedQuantity, targetPricePerUnit, deliveryLocation, requiredBy, null, null, null, null, null);
        }
    }

    public record BuyerRequirementResponse(
            Long id,
            Long buyerId,
            Long productId,
            String productName,
            BigDecimal requestedQuantity,
            QuantityUnit unit,
            BigDecimal targetPricePerUnit,
            QualityGrade minQuality,
            QualityGrade maxQuality,
            String deliveryLocation,
            LocalDate requiredBy,
            String deliveryWindow,
            RequirementStatus status,
            String varietyPreference,
            String packagingRequirements,
            String deliveryOrPickupMode,
            LocalDate expiresAt,
            String currency
    ) {
    }

    public record PublicRequirementSummary(
            Long id,
            Long productId,
            String productName,
            BigDecimal requestedQuantity,
            QuantityUnit unit,
            QualityGrade minQuality,
            LocalDate requiredBy,
            RequirementStatus status,
            String varietyPreference,
            String packagingRequirements,
            String deliveryOrPickupMode,
            LocalDate expiresAt,
            String currency
    ) {
    }

    @Transactional
    @PreAuthorize("hasAuthority('requirement:create')")
    public BuyerRequirementResponse createRequirement(
            AuthenticatedPrincipal principal,
            RequirementCreateRequest request
    ) {
        Buyer buyer = domainIdentityResolver.requireActiveBuyer(principal);
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new IllegalArgumentException("Product not found"));

        BuyerRequirement req = new BuyerRequirement();
        req.setBuyer(buyer);
        req.setProduct(product);
        req.setRequestedQuantity(request.requestedQuantity());
        req.setUnit(request.unit());
        req.setTargetPricePerUnit(request.targetPricePerUnit());
        req.setMinQuality(request.minQuality());
        req.setMaxQuality(request.maxQuality());
        req.setDeliveryLocation(request.deliveryLocation() != null
                ? request.deliveryLocation().trim()
                : buyer.getDeliveryLocation());
        req.setRequiredBy(request.requiredBy());
        req.setDeliveryWindow(request.deliveryWindow());
        req.setVarietyPreference(trimToNull(request.varietyPreference()));
        req.setPackagingRequirements(trimToNull(request.packagingRequirements()));
        req.setDeliveryOrPickupMode(trimToNull(request.deliveryOrPickupMode()));
        req.setExpiresAt(request.expiresAt());
        String currency = trimToNull(request.currency());
        req.setCurrency(currency != null ? currency.toUpperCase() : "INR");
        req.setStatus(RequirementStatus.OPEN);
        req = requirementRepository.save(req);
        return toResponse(req);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('requirement:read:own')")
    public List<BuyerRequirementResponse> listMyRequirements(AuthenticatedPrincipal principal) {
        domainIdentityResolver.requireActiveBuyer(principal);
        return requirementRepository.findByBuyerRoleAccountId(principal.roleAccountId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('requirement:read:own')")
    public BuyerRequirementResponse getMyRequirement(AuthenticatedPrincipal principal, Long requirementId) {
        domainIdentityResolver.requireActiveBuyer(principal);
        BuyerRequirement req = requirementRepository.findByIdAndBuyerRoleAccountId(
                        requirementId, principal.roleAccountId())
                .orElseThrow(() -> new AccessDeniedException("Buyer requirement is not accessible"));
        return toResponse(req);
    }

    @Transactional
    @PreAuthorize("hasAuthority('requirement:update:own') and @requirementGuard.isOwner(#requirementId, principal)")
    public BuyerRequirementResponse updateMyRequirement(
            AuthenticatedPrincipal principal,
            Long requirementId,
            RequirementUpdateRequest request
    ) {
        domainIdentityResolver.requireActiveBuyer(principal);
        BuyerRequirement req = requirementRepository.findByIdAndBuyerRoleAccountId(
                        requirementId, principal.roleAccountId())
                .orElseThrow(() -> new AccessDeniedException("Buyer requirement is not accessible"));

        if (request.requestedQuantity() != null) {
            req.setRequestedQuantity(request.requestedQuantity());
        }
        if (request.targetPricePerUnit() != null) {
            req.setTargetPricePerUnit(request.targetPricePerUnit());
        }
        if (request.deliveryLocation() != null) {
            req.setDeliveryLocation(request.deliveryLocation().trim());
        }
        if (request.requiredBy() != null) {
            req.setRequiredBy(request.requiredBy());
        }
        if (request.varietyPreference() != null) {
            req.setVarietyPreference(trimToNull(request.varietyPreference()));
        }
        if (request.packagingRequirements() != null) {
            req.setPackagingRequirements(trimToNull(request.packagingRequirements()));
        }
        if (request.deliveryOrPickupMode() != null) {
            req.setDeliveryOrPickupMode(trimToNull(request.deliveryOrPickupMode()));
        }
        if (request.expiresAt() != null) {
            req.setExpiresAt(request.expiresAt());
        }
        if (request.currency() != null && !request.currency().isBlank()) {
            req.setCurrency(request.currency().trim().toUpperCase());
        }
        return toResponse(requirementRepository.save(req));
    }

    @Transactional
    @PreAuthorize("hasAuthority('requirement:delete:own') and @requirementGuard.isOwner(#requirementId, principal)")
    public void deleteMyRequirement(AuthenticatedPrincipal principal, Long requirementId) {
        domainIdentityResolver.requireActiveBuyer(principal);
        BuyerRequirement req = requirementRepository.findByIdAndBuyerRoleAccountId(
                        requirementId, principal.roleAccountId())
                .orElseThrow(() -> new AccessDeniedException("Buyer requirement is not accessible"));
        requirementRepository.delete(req);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('marketplace:browse')")
    public List<PublicRequirementSummary> listPublicOpenRequirements() {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        return requirementRepository.findByStatusIn(List.of(RequirementStatus.OPEN, RequirementStatus.PARTIALLY_FULFILLED)).stream()
                .filter(r -> (r.getExpiresAt() == null || !r.getExpiresAt().isBefore(today))
                        && (r.getRequiredBy() == null || !r.getRequiredBy().isBefore(today)))
                // Commented by agent, reason: Include PARTIALLY_FULFILLED open requirements and exclude expired requirements by Asia/Kolkata date
                // return requirementRepository.findByStatus(RequirementStatus.OPEN).stream()
                // End commented by agent
                .map(r -> new PublicRequirementSummary(
                        r.getId(),
                        r.getProduct().getId(),
                        r.getProduct().getName(),
                        r.getRequestedQuantity(),
                        r.getUnit(),
                        r.getMinQuality(),
                        r.getRequiredBy(),
                        r.getStatus(),
                        r.getVarietyPreference(),
                        r.getPackagingRequirements(),
                        r.getDeliveryOrPickupMode(),
                        r.getExpiresAt(),
                        r.getCurrency()
                ))
                .toList();
    }

    private BuyerRequirementResponse toResponse(BuyerRequirement r) {
        Product product = r.getProduct();
        return new BuyerRequirementResponse(
                r.getId(),
                r.getBuyer().getId(),
                product != null ? product.getId() : null,
                product != null ? product.getName() : null,
                r.getRequestedQuantity(),
                r.getUnit(),
                r.getTargetPricePerUnit(),
                r.getMinQuality(),
                r.getMaxQuality(),
                r.getDeliveryLocation(),
                r.getRequiredBy(),
                r.getDeliveryWindow(),
                r.getStatus(),
                r.getVarietyPreference(),
                r.getPackagingRequirements(),
                r.getDeliveryOrPickupMode(),
                r.getExpiresAt(),
                r.getCurrency()
        );
    }

    private static String trimToNull(String val) {
        if (val == null) return null;
        String t = val.trim();
        return t.isEmpty() ? null : t;
    }
}
