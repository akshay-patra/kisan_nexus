package com.kisannexus.matching;

import com.kisannexus.common.enums.MatchStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MatchRepository extends JpaRepository<Match, Long> {

    List<Match> findByRequirementIdOrderByScoreDesc(Long requirementId);

    List<Match> findByRequirementIdAndMatchStatus(Long requirementId, MatchStatus status);

    Optional<Match> findByRequirementIdAndSupplyListingId(Long requirementId, Long supplyListingId);

    Optional<Match> findByRequirementIdAndAggregationId(Long requirementId, Long aggregationId);

    @Query("""
        SELECT m
        FROM Match m
        JOIN FETCH m.requirement r
        JOIN FETCH r.buyer
        JOIN FETCH r.product
        JOIN FETCH m.supplyListing s
        WHERE s.farmer.id = :farmerId
        ORDER BY m.score DESC, m.generatedAt DESC
        """)
    List<Match> findDirectFarmerMatches(@Param("farmerId") Long farmerId);
}
