package com.kisannexus.matching;

import com.kisannexus.common.enums.MatchStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MatchRepository extends JpaRepository<Match, Long> {

    List<Match> findByRequirementIdOrderByScoreDesc(Long requirementId);

    List<Match> findByRequirementIdAndMatchStatus(Long requirementId, MatchStatus status);

    Optional<Match> findByRequirementIdAndSupplyListingId(Long requirementId, Long supplyListingId);

    Optional<Match> findByRequirementIdAndAggregationId(Long requirementId, Long aggregationId);
}
