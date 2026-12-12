package com.kisannexus.buyers;

import com.kisannexus.common.enums.QualityGrade;
import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.products.Product;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
    name = "buyer_crop_preferences",
    indexes = {
        @Index(name = "idx_buyer_crop_pref_buyer", columnList = "buyer_id, crop_name")
    }
)
public class BuyerCropPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "buyer_id", nullable = false)
    private Buyer buyer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(name = "crop_name", nullable = false, length = 150)
    private String cropName;

    @Column(name = "preferred_variety", length = 120)
    private String preferredVariety;

    @Enumerated(EnumType.STRING)
    @Column(name = "preferred_quality", length = 20)
    private QualityGrade preferredQuality;

    @Column(name = "min_quantity", precision = 14, scale = 3)
    private BigDecimal minQuantity;

    @Column(name = "max_quantity", precision = 14, scale = 3)
    private BigDecimal maxQuantity;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private QuantityUnit unit;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public BuyerCropPreference() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Buyer getBuyer() { return buyer; }
    public void setBuyer(Buyer buyer) { this.buyer = buyer; }
    public Product getProduct() { return product; }
    public void setProduct(Product product) { this.product = product; }
    public String getCropName() { return cropName; }
    public void setCropName(String cropName) { this.cropName = cropName; }
    public String getPreferredVariety() { return preferredVariety; }
    public void setPreferredVariety(String preferredVariety) { this.preferredVariety = preferredVariety; }
    public QualityGrade getPreferredQuality() { return preferredQuality; }
    public void setPreferredQuality(QualityGrade preferredQuality) { this.preferredQuality = preferredQuality; }
    public BigDecimal getMinQuantity() { return minQuantity; }
    public void setMinQuantity(BigDecimal minQuantity) { this.minQuantity = minQuantity; }
    public BigDecimal getMaxQuantity() { return maxQuantity; }
    public void setMaxQuantity(BigDecimal maxQuantity) { this.maxQuantity = maxQuantity; }
    public QuantityUnit getUnit() { return unit; }
    public void setUnit(QuantityUnit unit) { this.unit = unit; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
