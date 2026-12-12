package com.kisannexus.buyers;

import com.kisannexus.common.enums.InquiryStatus;
import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.requirements.BuyerRequirement;
import com.kisannexus.supply.SupplyListing;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
    name = "buyer_inquiries",
    indexes = {
        @Index(name = "idx_buyer_inquiries_farmer", columnList = "farmer_id, status, updated_at"),
        @Index(name = "idx_buyer_inquiries_buyer", columnList = "buyer_id, status, updated_at"),
        @Index(name = "idx_buyer_inquiries_supply_req", columnList = "supply_listing_id, requirement_id")
    }
)
public class BuyerInquiry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "farmer_id", nullable = false)
    private Farmer farmer;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "buyer_id", nullable = false)
    private Buyer buyer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requirement_id")
    private BuyerRequirement requirement;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "supply_listing_id", nullable = false)
    private SupplyListing supplyListing;

    @Column(name = "proposed_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal proposedQuantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuantityUnit unit;

    @Column(name = "proposed_price_per_unit", precision = 12, scale = 2)
    private BigDecimal proposedPricePerUnit;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Column(nullable = false, length = 1200)
    private String message;

    @Column(name = "buyer_response", length = 1200)
    private String buyerResponse;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private InquiryStatus status = InquiryStatus.SENT;

    @Column(name = "viewed_at")
    private Instant viewedAt;

    @Column(name = "responded_at")
    private Instant respondedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public BuyerInquiry() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (currency == null) currency = "INR";
        if (status == null) status = InquiryStatus.SENT;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Farmer getFarmer() { return farmer; }
    public void setFarmer(Farmer farmer) { this.farmer = farmer; }
    public Buyer getBuyer() { return buyer; }
    public void setBuyer(Buyer buyer) { this.buyer = buyer; }
    public BuyerRequirement getRequirement() { return requirement; }
    public void setRequirement(BuyerRequirement requirement) { this.requirement = requirement; }
    public SupplyListing getSupplyListing() { return supplyListing; }
    public void setSupplyListing(SupplyListing supplyListing) { this.supplyListing = supplyListing; }
    public BigDecimal getProposedQuantity() { return proposedQuantity; }
    public void setProposedQuantity(BigDecimal proposedQuantity) { this.proposedQuantity = proposedQuantity; }
    public QuantityUnit getUnit() { return unit; }
    public void setUnit(QuantityUnit unit) { this.unit = unit; }
    public BigDecimal getProposedPricePerUnit() { return proposedPricePerUnit; }
    public void setProposedPricePerUnit(BigDecimal proposedPricePerUnit) { this.proposedPricePerUnit = proposedPricePerUnit; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getBuyerResponse() { return buyerResponse; }
    public void setBuyerResponse(String buyerResponse) { this.buyerResponse = buyerResponse; }
    public InquiryStatus getStatus() { return status; }
    public void setStatus(InquiryStatus status) { this.status = status; }
    public Instant getViewedAt() { return viewedAt; }
    public void setViewedAt(Instant viewedAt) { this.viewedAt = viewedAt; }
    public Instant getRespondedAt() { return respondedAt; }
    public void setRespondedAt(Instant respondedAt) { this.respondedAt = respondedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
