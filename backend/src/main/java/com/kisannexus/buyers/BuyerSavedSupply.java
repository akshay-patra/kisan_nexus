package com.kisannexus.buyers;

import com.kisannexus.supply.SupplyListing;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
        name = "buyer_saved_supply_listings",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_buyer_saved_supply",
                columnNames = {"buyer_id", "supply_listing_id"}
        ),
        indexes = @Index(name = "idx_buyer_saved_supply_buyer", columnList = "buyer_id, created_at")
)
public class BuyerSavedSupply {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "buyer_id", nullable = false)
    private Buyer buyer;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "supply_listing_id", nullable = false)
    private SupplyListing supplyListing;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public BuyerSavedSupply() {
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Buyer getBuyer() { return buyer; }
    public void setBuyer(Buyer buyer) { this.buyer = buyer; }
    public SupplyListing getSupplyListing() { return supplyListing; }
    public void setSupplyListing(SupplyListing supplyListing) { this.supplyListing = supplyListing; }
    public Instant getCreatedAt() { return createdAt; }
}
