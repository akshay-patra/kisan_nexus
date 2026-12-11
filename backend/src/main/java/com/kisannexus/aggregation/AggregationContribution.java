package com.kisannexus.aggregation;

import com.kisannexus.common.enums.ContributionStatus;
import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.supply.SupplyListing;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
    name = "aggregation_contributions",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_aggregation_supply",
            columnNames = {"aggregation_id", "supply_listing_id"}
        )
    },
    indexes = {
        @Index(name = "idx_agg_contrib_agg_id", columnList = "aggregation_id"),
        @Index(name = "idx_agg_contrib_farmer_id", columnList = "farmer_id")
    }
)
public class AggregationContribution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "aggregation_id", nullable = false)
    private Aggregation aggregation;

    @ManyToOne(optional = false)
    @JoinColumn(name = "supply_listing_id", nullable = false)
    private SupplyListing supplyListing;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "farmer_id", nullable = false)
    private Farmer farmer;

// Commented by agent, reason: Replaced Double contributedQuantity with BigDecimal and added unit, agreedPricePerUnit, contributionStatus, and createdAt
//     @Column(nullable = false)
//     private Double contributedQuantity;
// End commented by agent

    @Column(name = "contributed_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal contributedQuantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuantityUnit unit;

    @Column(name = "agreed_price_per_unit", precision = 12, scale = 2)
    private BigDecimal agreedPricePerUnit;

    @Enumerated(EnumType.STRING)
    @Column(name = "contribution_status", nullable = false, length = 20)
    private ContributionStatus contributionStatus = ContributionStatus.PLEDGED;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public AggregationContribution() {
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (contributionStatus == null) {
            contributionStatus = ContributionStatus.PLEDGED;
        }
    }

    public Long getId() {
        return id;
    }

    public Aggregation getAggregation() {
        return aggregation;
    }

    public void setAggregation(Aggregation aggregation) {
        this.aggregation = aggregation;
    }

    public SupplyListing getSupplyListing() {
        return supplyListing;
    }

    public void setSupplyListing(SupplyListing supplyListing) {
        this.supplyListing = supplyListing;
    }

    public Farmer getFarmer() {
        return farmer;
    }

    public void setFarmer(Farmer farmer) {
        this.farmer = farmer;
    }

// Commented by agent, reason: Replaced Double contributedQuantity getter/setter with BigDecimal
//     public Double getContributedQuantity() {
//         return contributedQuantity;
//     }
// 
//     public void setContributedQuantity(Double contributedQuantity) {
//         this.contributedQuantity = contributedQuantity;
//     }
// End commented by agent

    public BigDecimal getContributedQuantity() {
        return contributedQuantity;
    }

    public void setContributedQuantity(BigDecimal contributedQuantity) {
        this.contributedQuantity = contributedQuantity;
    }

    public QuantityUnit getUnit() {
        return unit;
    }

    public void setUnit(QuantityUnit unit) {
        this.unit = unit;
    }

    public BigDecimal getAgreedPricePerUnit() {
        return agreedPricePerUnit;
    }

    public void setAgreedPricePerUnit(BigDecimal agreedPricePerUnit) {
        this.agreedPricePerUnit = agreedPricePerUnit;
    }

    public ContributionStatus getContributionStatus() {
        return contributionStatus;
    }

    public void setContributionStatus(ContributionStatus contributionStatus) {
        this.contributionStatus = contributionStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
