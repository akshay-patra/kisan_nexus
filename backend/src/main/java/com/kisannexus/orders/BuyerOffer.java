package com.kisannexus.orders;

import com.kisannexus.buyers.Buyer;
import com.kisannexus.common.enums.OfferStatus;
import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.requirements.BuyerRequirement;
import com.kisannexus.supply.SupplyListing;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
    name = "buyer_offers",
    indexes = {
        @Index(name = "idx_buyer_offers_farmer_status", columnList = "farmer_id, status, updated_at"),
        @Index(name = "idx_buyer_offers_buyer_status", columnList = "buyer_id, status, updated_at"),
        @Index(name = "idx_buyer_offers_supply", columnList = "supply_listing_id, status")
    }
)
public class BuyerOffer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "buyer_id", nullable = false)
    private Buyer buyer;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "farmer_id", nullable = false)
    private Farmer farmer;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "supply_listing_id", nullable = false)
    private SupplyListing supplyListing;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requirement_id")
    private BuyerRequirement requirement;

    @Column(name = "initiated_by", nullable = false, length = 20)
    private String initiatedBy = "BUYER";

    @Column(name = "offered_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal offeredQuantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuantityUnit unit;

    @Column(name = "original_asking_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal originalAskingPrice;

    @Column(name = "offered_price_per_unit", nullable = false, precision = 12, scale = 2)
    private BigDecimal offeredPricePerUnit;

    @Column(name = "current_proposed_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal currentProposedPrice;

    @Column(name = "current_proposed_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal currentProposedQuantity;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Column(name = "delivery_terms", length = 500)
    private String deliveryTerms;

    @Column(name = "pickup_location", length = 500)
    private String pickupLocation;

    @Column(name = "buyer_message", length = 1200)
    private String buyerMessage;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OfferStatus status = OfferStatus.PENDING;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "farmer_accepted_at")
    private Instant farmerAcceptedAt;

    @Column(name = "buyer_accepted_at")
    private Instant buyerAcceptedAt;

    @Column(name = "created_order_id")
    private Long createdOrderId;

    @Version
    @Column(nullable = false)
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public BuyerOffer() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (currency == null) currency = "INR";
        if (status == null) status = OfferStatus.PENDING;
        if (initiatedBy == null) initiatedBy = "BUYER";
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Buyer getBuyer() { return buyer; }
    public void setBuyer(Buyer buyer) { this.buyer = buyer; }
    public Farmer getFarmer() { return farmer; }
    public void setFarmer(Farmer farmer) { this.farmer = farmer; }
    public SupplyListing getSupplyListing() { return supplyListing; }
    public void setSupplyListing(SupplyListing supplyListing) { this.supplyListing = supplyListing; }
    public BuyerRequirement getRequirement() { return requirement; }
    public void setRequirement(BuyerRequirement requirement) { this.requirement = requirement; }
    public String getInitiatedBy() { return initiatedBy; }
    public void setInitiatedBy(String initiatedBy) { this.initiatedBy = initiatedBy; }
    public BigDecimal getOfferedQuantity() { return offeredQuantity; }
    public void setOfferedQuantity(BigDecimal offeredQuantity) { this.offeredQuantity = offeredQuantity; }
    public QuantityUnit getUnit() { return unit; }
    public void setUnit(QuantityUnit unit) { this.unit = unit; }
    public BigDecimal getOriginalAskingPrice() { return originalAskingPrice; }
    public void setOriginalAskingPrice(BigDecimal originalAskingPrice) { this.originalAskingPrice = originalAskingPrice; }
    public BigDecimal getOfferedPricePerUnit() { return offeredPricePerUnit; }
    public void setOfferedPricePerUnit(BigDecimal offeredPricePerUnit) { this.offeredPricePerUnit = offeredPricePerUnit; }
    public BigDecimal getCurrentProposedPrice() { return currentProposedPrice; }
    public void setCurrentProposedPrice(BigDecimal currentProposedPrice) { this.currentProposedPrice = currentProposedPrice; }
    public BigDecimal getCurrentProposedQuantity() { return currentProposedQuantity; }
    public void setCurrentProposedQuantity(BigDecimal currentProposedQuantity) { this.currentProposedQuantity = currentProposedQuantity; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getDeliveryTerms() { return deliveryTerms; }
    public void setDeliveryTerms(String deliveryTerms) { this.deliveryTerms = deliveryTerms; }
    public String getPickupLocation() { return pickupLocation; }
    public void setPickupLocation(String pickupLocation) { this.pickupLocation = pickupLocation; }
    public String getBuyerMessage() { return buyerMessage; }
    public void setBuyerMessage(String buyerMessage) { this.buyerMessage = buyerMessage; }
    public OfferStatus getStatus() { return status; }
    public void setStatus(OfferStatus status) { this.status = status; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
    public Instant getFarmerAcceptedAt() { return farmerAcceptedAt; }
    public void setFarmerAcceptedAt(Instant farmerAcceptedAt) { this.farmerAcceptedAt = farmerAcceptedAt; }
    public Instant getBuyerAcceptedAt() { return buyerAcceptedAt; }
    public void setBuyerAcceptedAt(Instant buyerAcceptedAt) { this.buyerAcceptedAt = buyerAcceptedAt; }
    public Long getCreatedOrderId() { return createdOrderId; }
    public void setCreatedOrderId(Long createdOrderId) { this.createdOrderId = createdOrderId; }
    public Long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
