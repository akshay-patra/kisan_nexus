package com.kisannexus.requirements;

import com.kisannexus.buyers.Buyer;
import com.kisannexus.common.enums.QualityGrade;
import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.common.enums.RequirementStatus;
import com.kisannexus.products.Product;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
    name = "buyer_requirements",
    indexes = {
        @Index(name = "idx_buyer_req_buyer_id", columnList = "buyer_id"),
        @Index(name = "idx_buyer_req_product_status_reqby", columnList = "product_id, status, required_by")
    }
)
public class BuyerRequirement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "buyer_id", nullable = false)
    private Buyer buyer;

    @ManyToOne(optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

// Commented by agent, reason: Replaced Double quantity/targetPrice, quality, and requiredDate with BigDecimal requestedQuantity/targetPricePerUnit, currency, min/maxQuality, requiredBy, deliveryWindow, status, and timestamps
//     @Column(nullable = false)
//     private Double quantity;
// 
//     @Enumerated(EnumType.STRING)
//     @Column(nullable = false, length = 20)
//     private QuantityUnit unit;
// 
//     @Column
//     private Double targetPrice;
// 
//     @Enumerated(EnumType.STRING)
//     @Column(nullable = false, length = 20)
//     private QualityGrade quality;
// 
//     @Column(length = 500)
//     private String deliveryLocation;
// 
//     @Column(nullable = false)
//     private LocalDate requiredDate;
// End commented by agent

    @Column(name = "requested_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal requestedQuantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuantityUnit unit;

    @Column(name = "target_price_per_unit", precision = 12, scale = 2)
    private BigDecimal targetPricePerUnit;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Enumerated(EnumType.STRING)
    @Column(name = "min_quality", nullable = false, length = 20)
    private QualityGrade minQuality;

    @Enumerated(EnumType.STRING)
    @Column(name = "max_quality", length = 20)
    private QualityGrade maxQuality;

    @Column(name = "delivery_location", length = 500)
    private String deliveryLocation;

    @Column(name = "required_by", nullable = false)
    private LocalDate requiredBy;

    @Column(name = "delivery_window", length = 100)
    private String deliveryWindow;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RequirementStatus status = RequirementStatus.OPEN;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public BuyerRequirement() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (currency == null) {
            currency = "INR";
        }
        if (status == null) {
            status = RequirementStatus.OPEN;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Buyer getBuyer() {
        return buyer;
    }

    public void setBuyer(Buyer buyer) {
        this.buyer = buyer;
    }

    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
    }

// Commented by agent, reason: Replaced Double quantity/targetPrice, quality, and requiredDate getters/setters with BigDecimal and status/window fields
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
//     public Double getTargetPrice() {
//         return targetPrice;
//     }
// 
//     public void setTargetPrice(Double targetPrice) {
//         this.targetPrice = targetPrice;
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
//     public String getDeliveryLocation() {
//         return deliveryLocation;
//     }
// 
//     public void setDeliveryLocation(String deliveryLocation) {
//         this.deliveryLocation = deliveryLocation;
//     }
// 
//     public LocalDate getRequiredDate() {
//         return requiredDate;
//     }
// 
//     public void setRequiredDate(LocalDate requiredDate) {
//         this.requiredDate = requiredDate;
//     }
// End commented by agent

    public BigDecimal getRequestedQuantity() {
        return requestedQuantity;
    }

    public void setRequestedQuantity(BigDecimal requestedQuantity) {
        this.requestedQuantity = requestedQuantity;
    }

    public QuantityUnit getUnit() {
        return unit;
    }

    public void setUnit(QuantityUnit unit) {
        this.unit = unit;
    }

    public BigDecimal getTargetPricePerUnit() {
        return targetPricePerUnit;
    }

    public void setTargetPricePerUnit(BigDecimal targetPricePerUnit) {
        this.targetPricePerUnit = targetPricePerUnit;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public QualityGrade getMinQuality() {
        return minQuality;
    }

    public void setMinQuality(QualityGrade minQuality) {
        this.minQuality = minQuality;
    }

    public QualityGrade getMaxQuality() {
        return maxQuality;
    }

    public void setMaxQuality(QualityGrade maxQuality) {
        this.maxQuality = maxQuality;
    }

    public String getDeliveryLocation() {
        return deliveryLocation;
    }

    public void setDeliveryLocation(String deliveryLocation) {
        this.deliveryLocation = deliveryLocation;
    }

    public LocalDate getRequiredBy() {
        return requiredBy;
    }

    public void setRequiredBy(LocalDate requiredBy) {
        this.requiredBy = requiredBy;
    }

    public String getDeliveryWindow() {
        return deliveryWindow;
    }

    public void setDeliveryWindow(String deliveryWindow) {
        this.deliveryWindow = deliveryWindow;
    }

    public RequirementStatus getStatus() {
        return status;
    }

    public void setStatus(RequirementStatus status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
