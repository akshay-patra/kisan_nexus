package com.kisannexus.supply;

import com.kisannexus.common.enums.QualityGrade;
import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.common.enums.SupplyStatus;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.products.Product;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
    name = "supply_listings",
    indexes = {
        @Index(name = "idx_supply_farmer_id", columnList = "farmer_id"),
        @Index(name = "idx_supply_product_status_avail", columnList = "product_id, status, available_from")
    }
)
public class SupplyListing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "farmer_id", nullable = false)
    private Farmer farmer;

    @ManyToOne(optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

// Commented by agent, reason: Replaced Double quantity/expectedPrice and single availableDate with BigDecimal quantityAvailable/quantityReserved, expectedPricePerUnit, currency, harvest/availability window, version, and timestamps
//     @Column(nullable = false)
//     private Double quantity;
// 
//     @Enumerated(EnumType.STRING)
//     @Column(nullable = false, length = 20)
//     private QuantityUnit unit;
// 
//     @Column(nullable = false)
//     private Double expectedPrice;
// 
//     @Enumerated(EnumType.STRING)
//     @Column(nullable = false, length = 20)
//     private QualityGrade quality;
// 
//     @Column(length = 500)
//     private String location;
// 
//     @Column(nullable = false)
//     private LocalDate availableDate;
// 
//     @Enumerated(EnumType.STRING)
//     @Column(nullable = false, length = 30)
//     private SupplyStatus status = SupplyStatus.AVAILABLE;
// End commented by agent

    @Column(name = "quantity_available", nullable = false, precision = 14, scale = 3)
    private BigDecimal quantityAvailable;

    @Column(name = "quantity_reserved", nullable = false, precision = 14, scale = 3)
    private BigDecimal quantityReserved = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuantityUnit unit;

    @Column(name = "expected_price_per_unit", nullable = false, precision = 12, scale = 2)
    private BigDecimal expectedPricePerUnit;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QualityGrade quality;

    @Column(length = 500)
    private String location;

    @Column(name = "harvest_date")
    private LocalDate harvestDate;

    @Column(name = "available_from", nullable = false)
    private LocalDate availableFrom;

    @Column(name = "available_until")
    private LocalDate availableUntil;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private SupplyStatus status = SupplyStatus.AVAILABLE;

    @Version
    @Column(nullable = false)
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public SupplyListing() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (quantityReserved == null) {
            quantityReserved = BigDecimal.ZERO;
        }
        if (currency == null) {
            currency = "INR";
        }
        if (status == null) {
            status = SupplyStatus.AVAILABLE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Farmer getFarmer() {
        return farmer;
    }

    public void setFarmer(Farmer farmer) {
        this.farmer = farmer;
    }

    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
    }

// Commented by agent, reason: Replaced Double quantity/expectedPrice and availableDate getters/setters with BigDecimal and availability window
//     public Double getQuantity() {
//         return quantity;
//     }
// 
//     public void setQuantity(Double quantity) {
//         this.quantity = quantity;
//     }
// 
//     public QuantityUnit getUnit() {
//         return unit;
//     }
// 
//     public void setUnit(QuantityUnit unit) {
//         this.unit = unit;
//     }
// 
//     public Double getExpectedPrice() {
//         return expectedPrice;
//     }
// 
//     public void setExpectedPrice(Double expectedPrice) {
//         this.expectedPrice = expectedPrice;
//     }
// 
//     public QualityGrade getQuality() {
//         return quality;
//     }
// 
//     public void setQuality(QualityGrade quality) {
//         this.quality = quality;
//     }
// 
//     public String getLocation() {
//         return location;
//     }
// 
//     public void setLocation(String location) {
//         this.location = location;
//     }
// 
//     public LocalDate getAvailableDate() {
//         return availableDate;
//     }
// 
//     public void setAvailableDate(LocalDate availableDate) {
//         this.availableDate = availableDate;
//     }
// End commented by agent

    public BigDecimal getQuantityAvailable() {
        return quantityAvailable;
    }

    public void setQuantityAvailable(BigDecimal quantityAvailable) {
        this.quantityAvailable = quantityAvailable;
    }

    public BigDecimal getQuantityReserved() {
        return quantityReserved;
    }

    public void setQuantityReserved(BigDecimal quantityReserved) {
        this.quantityReserved = quantityReserved;
    }

    public BigDecimal getUnreservedQuantity() {
        BigDecimal avail = quantityAvailable == null ? BigDecimal.ZERO : quantityAvailable;
        BigDecimal reserved = quantityReserved == null ? BigDecimal.ZERO : quantityReserved;
        return avail.subtract(reserved);
    }

    public QuantityUnit getUnit() {
        return unit;
    }

    public void setUnit(QuantityUnit unit) {
        this.unit = unit;
    }

    public BigDecimal getExpectedPricePerUnit() {
        return expectedPricePerUnit;
    }

    public void setExpectedPricePerUnit(BigDecimal expectedPricePerUnit) {
        this.expectedPricePerUnit = expectedPricePerUnit;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public QualityGrade getQuality() {
        return quality;
    }

    public void setQuality(QualityGrade quality) {
        this.quality = quality;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public LocalDate getHarvestDate() {
        return harvestDate;
    }

    public void setHarvestDate(LocalDate harvestDate) {
        this.harvestDate = harvestDate;
    }

    public LocalDate getAvailableFrom() {
        return availableFrom;
    }

    public void setAvailableFrom(LocalDate availableFrom) {
        this.availableFrom = availableFrom;
    }

    public LocalDate getAvailableUntil() {
        return availableUntil;
    }

    public void setAvailableUntil(LocalDate availableUntil) {
        this.availableUntil = availableUntil;
    }

    public SupplyStatus getStatus() {
        return status;
    }

    public void setStatus(SupplyStatus status) {
        this.status = status;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
