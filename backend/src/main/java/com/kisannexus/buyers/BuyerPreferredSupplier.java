package com.kisannexus.buyers;

import com.kisannexus.farmers.Farmer;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
        name = "buyer_preferred_suppliers",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_buyer_preferred_supplier",
                columnNames = {"buyer_id", "farmer_id"}
        ),
        indexes = @Index(name = "idx_buyer_preferred_supplier_buyer", columnList = "buyer_id, created_at")
)
public class BuyerPreferredSupplier {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "buyer_id", nullable = false)
    private Buyer buyer;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "farmer_id", nullable = false)
    private Farmer farmer;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public BuyerPreferredSupplier() {
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Buyer getBuyer() { return buyer; }
    public void setBuyer(Buyer buyer) { this.buyer = buyer; }
    public Farmer getFarmer() { return farmer; }
    public void setFarmer(Farmer farmer) { this.farmer = farmer; }
    public Instant getCreatedAt() { return createdAt; }
}
