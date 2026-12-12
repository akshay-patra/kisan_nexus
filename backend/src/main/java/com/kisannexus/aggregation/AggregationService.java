package com.kisannexus.aggregation;

import com.kisannexus.authorization.DomainIdentityResolver;
import com.kisannexus.common.enums.AggregationStatus;
import com.kisannexus.common.enums.ContributionStatus;
import com.kisannexus.common.enums.QualityGrade;
import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.common.util.UnitConverter;
import com.kisannexus.fpos.FpoMember;
import com.kisannexus.products.Product;
import com.kisannexus.products.ProductRepository;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.supply.SupplyListing;
import com.kisannexus.supply.SupplyReservationService;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Manages FPO aggregations and ensures committed Quantity reconciles with active contributions
 * under strict FPO membership and farmer ownership checks.
 */
@Service
public class AggregationService {

    private final AggregationRepository aggregationRepository;
    private final AggregationContributionRepository contributionRepository;
    private final SupplyReservationService supplyReservationService;
    private final ProductRepository productRepository;
    private final DomainIdentityResolver domainIdentityResolver;

    public AggregationService(
            AggregationRepository aggregationRepository,
            AggregationContributionRepository contributionRepository,
            SupplyReservationService supplyReservationService,
            ProductRepository productRepository,
            DomainIdentityResolver domainIdentityResolver
    ) {
        this.aggregationRepository = aggregationRepository;
        this.contributionRepository = contributionRepository;
        this.supplyReservationService = supplyReservationService;
        this.productRepository = productRepository;
        this.domainIdentityResolver = domainIdentityResolver;
    }

    public record AggregationCreateRequest(
            @NotNull Long productId,
            @NotNull @DecimalMin("0.001") BigDecimal targetQuantity,
            @NotNull QuantityUnit unit,
            QualityGrade qualityGrade,
            @NotBlank String location,
            String destination,
            @NotNull LocalDate aggregationDate,
            String deliveryWindow
    ) {
    }

    public record ContributionRequest(
            @NotNull Long supplyListingId,
            @NotNull @DecimalMin("0.001") BigDecimal quantity,
            @NotNull QuantityUnit unit,
            BigDecimal agreedPricePerUnit
    ) {
    }

    public record AggregationResponse(
            Long id,
            Long fpoId,
            String fpoName,
            Long productId,
            String productName,
            BigDecimal targetQuantity,
            BigDecimal committedQuantity,
            QuantityUnit unit,
            AggregationStatus aggregationStatus,
            LocalDate aggregationDate
    ) {
    }

    public record ContributionResponse(
            Long id,
            Long aggregationId,
            Long supplyListingId,
            Long farmerId,
            BigDecimal contributedQuantity,
            QuantityUnit unit,
            ContributionStatus contributionStatus
    ) {
    }

    @Transactional
    @PreAuthorize("hasAuthority('aggregation:create') and @fpoGuard.isActiveAdmin(#fpoId, principal)")
    public AggregationResponse createAggregation(
            Long fpoId,
            AggregationCreateRequest request,
            AuthenticatedPrincipal principal
    ) {
        FpoMember adminMember = domainIdentityResolver.requireActiveFpoMembership(principal, fpoId, true);
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new IllegalArgumentException("Product not found"));

        Aggregation agg = new Aggregation();
        agg.setFpo(adminMember.getFpo());
        agg.setProduct(product);
        agg.setTargetQuantity(request.targetQuantity());
        agg.setCommittedQuantity(BigDecimal.ZERO);
        agg.setUnit(request.unit());
        agg.setQualityGrade(request.qualityGrade());
        agg.setLocation(request.location().trim());
        agg.setDestination(request.destination() != null ? request.destination().trim() : null);
        agg.setAggregationDate(request.aggregationDate());
        agg.setDeliveryWindow(request.deliveryWindow());
        agg.setAggregationStatus(AggregationStatus.OPEN);
        agg = aggregationRepository.save(agg);

        return new AggregationResponse(
                agg.getId(),
                agg.getFpo().getId(),
                agg.getFpo().getFpoName(),
                agg.getProduct().getId(),
                agg.getProduct().getName(),
                agg.getTargetQuantity(),
                agg.getCommittedQuantity(),
                agg.getUnit(),
                agg.getAggregationStatus(),
                agg.getAggregationDate()
        );
    }

    @Transactional
    @PreAuthorize("(hasAuthority('aggregation:manage') and @fpoGuard.canManageAggregation(#aggregationId, principal)) or (hasAuthority('aggregation:contribute') and @supplyGuard.isOwner(#request.supplyListingId(), principal))")
    public ContributionResponse addContributionForPrincipal(
            Long aggregationId,
            ContributionRequest request,
            AuthenticatedPrincipal principal
    ) {
        AggregationContribution contribution = addContributionInternal(
                aggregationId,
                request.supplyListingId(),
                request.quantity(),
                request.unit(),
                request.agreedPricePerUnit()
        );
        return new ContributionResponse(
                contribution.getId(),
                contribution.getAggregation().getId(),
                contribution.getSupplyListing().getId(),
                contribution.getFarmer().getId(),
                contribution.getContributedQuantity(),
                contribution.getUnit(),
                contribution.getContributionStatus()
        );
    }

    @Transactional
    @PreAuthorize("hasAuthority('aggregation:manage') and @fpoGuard.canManageAggregation(#aggregationId, authentication.principal)")
    public AggregationContribution addContribution(
            Long aggregationId,
            Long supplyListingId,
            BigDecimal quantity,
            QuantityUnit unit,
            BigDecimal agreedPricePerUnit
    ) {
        return addContributionInternal(aggregationId, supplyListingId, quantity, unit, agreedPricePerUnit);
    }

    private AggregationContribution addContributionInternal(
            Long aggregationId,
            Long supplyListingId,
            BigDecimal quantity,
            QuantityUnit unit,
            BigDecimal agreedPricePerUnit
    ) {
        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Contribution quantity must be positive");
        }

        Aggregation aggregation = aggregationRepository.findByIdForUpdate(aggregationId)
                .orElseThrow(() -> new IllegalArgumentException("Aggregation not found"));

        if (aggregation.getAggregationStatus() == AggregationStatus.CANCELLED
                || aggregation.getAggregationStatus() == AggregationStatus.COMPLETED) {
            throw new IllegalStateException("Cannot contribute to aggregation in status " + aggregation.getAggregationStatus());
        }

        SupplyListing reservedListing = supplyReservationService.reserveSupply(supplyListingId, quantity, unit);
        BigDecimal qtyInAggUnit = UnitConverter.convert(quantity, unit, aggregation.getUnit());

        AggregationContribution contribution = new AggregationContribution();
        contribution.setAggregation(aggregation);
        contribution.setSupplyListing(reservedListing);
        contribution.setFarmer(reservedListing.getFarmer());
        contribution.setContributedQuantity(qtyInAggUnit);
        contribution.setUnit(aggregation.getUnit());
        contribution.setAgreedPricePerUnit(agreedPricePerUnit);
        contribution.setContributionStatus(ContributionStatus.PLEDGED);
        contribution = contributionRepository.save(contribution);

        BigDecimal reconciledTotal = contributionRepository.sumActiveQuantityByAggregationId(
                aggregation.getId(),
                ContributionStatus.CANCELLED
        );
        if (reconciledTotal.compareTo(aggregation.getTargetQuantity()) > 0) {
            throw new IllegalStateException("Contributions exceed aggregation target quantity");
        }
        aggregation.setCommittedQuantity(reconciledTotal);
        if (reconciledTotal.compareTo(aggregation.getTargetQuantity()) == 0) {
            aggregation.setAggregationStatus(AggregationStatus.READY);
        }
        aggregationRepository.save(aggregation);

        return contribution;
    }
}
