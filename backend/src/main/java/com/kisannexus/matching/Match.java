package com.kisannexus.matching;

import com.kisannexus.aggregation.Aggregation;
import com.kisannexus.common.enums.MatchStatus;
import com.kisannexus.common.enums.MatchTier;
import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.requirements.BuyerRequirement;
import com.kisannexus.supply.SupplyListing;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Candidate match between a buyer requirement and either a supply listing or an FPO aggregation.
 */
@Entity
@Table(
    name = "matches",
    indexes = {
        @Index(name = "idx_matches_req_status", columnList = "requirement_id, match_status"),
        @Index(name = "idx_matches_supply_id", columnList = "supply_listing_id"),
        @Index(name = "idx_matches_agg_id", columnList = "aggregation_id")
    }
)
public class Match {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "requirement_id", nullable = false)
    private BuyerRequirement requirement;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supply_listing_id")
    private SupplyListing supplyListing;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "aggregation_id")
    private Aggregation aggregation;

    @Column(name = "matched_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal matchedQuantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuantityUnit unit;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal score;

    @Column(name = "score_breakdown_json", columnDefinition = "TEXT")
    private String scoreBreakdownJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_status", nullable = false, length = 20)
    private MatchStatus matchStatus = MatchStatus.SUGGESTED;

    @Column(name = "generated_at", nullable = false)
    private Instant generatedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(length = 1000)
    private String explanation;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_tier", length = 30)
    private MatchTier matchTier;

    @Column(name = "missing_fields_json", columnDefinition = "TEXT")
    private String missingFieldsJson;

    @Column(name = "recommended_actions_json", columnDefinition = "TEXT")
    private String recommendedActionsJson;

    @Column(name = "criteria_weights_json", columnDefinition = "TEXT")
    private String criteriaWeightsJson;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Match() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (generatedAt == null) {
            generatedAt = now;
        }
        updatedAt = now;
        if (matchStatus == null) {
            matchStatus = MatchStatus.SUGGESTED;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public BuyerRequirement getRequirement() {
        return requirement;
    }

    public void setRequirement(BuyerRequirement requirement) {
        this.requirement = requirement;
    }

    public SupplyListing getSupplyListing() {
        return supplyListing;
    }

    public void setSupplyListing(SupplyListing supplyListing) {
        this.supplyListing = supplyListing;
    }

    public Aggregation getAggregation() {
        return aggregation;
    }

    public void setAggregation(Aggregation aggregation) {
        this.aggregation = aggregation;
    }

    public BigDecimal getMatchedQuantity() {
        return matchedQuantity;
    }

    public void setMatchedQuantity(BigDecimal matchedQuantity) {
        this.matchedQuantity = matchedQuantity;
    }

    public QuantityUnit getUnit() {
        return unit;
    }

    public void setUnit(QuantityUnit unit) {
        this.unit = unit;
    }

    public BigDecimal getScore() {
        return score;
    }

    public void setScore(BigDecimal score) {
        this.score = score;
    }

    public String getScoreBreakdownJson() {
        return scoreBreakdownJson;
    }

    public void setScoreBreakdownJson(String scoreBreakdownJson) {
        this.scoreBreakdownJson = scoreBreakdownJson;
    }

    public MatchStatus getMatchStatus() {
        return matchStatus;
    }

    public void setMatchStatus(MatchStatus matchStatus) {
        this.matchStatus = matchStatus;
    }

    public Instant getGeneratedAt() {
        return generatedAt;
    }

    public void setGeneratedAt(Instant generatedAt) {
        this.generatedAt = generatedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public String getExplanation() {
        return explanation;
    }

    public void setExplanation(String explanation) {
        this.explanation = explanation;
    }

    public MatchTier getMatchTier() {
        return matchTier;
    }

    public void setMatchTier(MatchTier matchTier) {
        this.matchTier = matchTier;
    }

    public String getMissingFieldsJson() {
        return missingFieldsJson;
    }

    public void setMissingFieldsJson(String missingFieldsJson) {
        this.missingFieldsJson = missingFieldsJson;
    }

    public String getRecommendedActionsJson() {
        return recommendedActionsJson;
    }

    public void setRecommendedActionsJson(String recommendedActionsJson) {
        this.recommendedActionsJson = recommendedActionsJson;
    }

    public String getCriteriaWeightsJson() {
        return criteriaWeightsJson;
    }

    public void setCriteriaWeightsJson(String criteriaWeightsJson) {
        this.criteriaWeightsJson = criteriaWeightsJson;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
