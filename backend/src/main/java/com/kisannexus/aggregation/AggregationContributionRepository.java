package com.kisannexus.aggregation;

import com.kisannexus.common.enums.ContributionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface AggregationContributionRepository
        extends JpaRepository<AggregationContribution, Long> {

    List<AggregationContribution>
    findByAggregationId(Long aggregationId);

    List<AggregationContribution>
    findBySupplyListingId(Long supplyListingId);

    List<AggregationContribution> findByFarmerId(Long farmerId);

    @Query("""
        SELECT COALESCE(SUM(c.contributedQuantity), 0)
        FROM AggregationContribution c
        WHERE c.aggregation.id = :aggregationId
          AND c.contributionStatus <> :excludedStatus
        """)
    BigDecimal sumActiveQuantityByAggregationId(
            @Param("aggregationId") Long aggregationId,
            @Param("excludedStatus") ContributionStatus excludedStatus
    );
}