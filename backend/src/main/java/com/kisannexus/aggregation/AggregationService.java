package com.kisannexus.aggregation;

import com.kisannexus.common.enums.AggregationStatus;
import com.kisannexus.common.enums.ContributionStatus;
import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.common.util.UnitConverter;
import com.kisannexus.supply.SupplyListing;
import com.kisannexus.supply.SupplyReservationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * Manages FPO aggregations and ensures committedQuantity reconciles with active contributions.
 */
@Service
public class AggregationService {

    private final AggregationRepository aggregationRepository;
    private final AggregationContributionRepository contributionRepository;
    private final SupplyReservationService supplyReservationService;

    public AggregationService(
            AggregationRepository aggregationRepository,
            AggregationContributionRepository contributionRepository,
            SupplyReservationService supplyReservationService
    ) {
        this.aggregationRepository = aggregationRepository;
        this.contributionRepository = contributionRepository;
        this.supplyReservationService = supplyReservationService;
    }

    @Transactional
    public AggregationContribution addContribution(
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
