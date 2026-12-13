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

    @ManyToOne
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(name = "requested_quantity", precision = 14, scale = 3)
    private BigDecimal requestedQuantity;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private QuantityUnit unit;

    @Column(name = "target_price_per_unit", precision = 12, scale = 2)
    private BigDecimal targetPricePerUnit;

    @Column(name = "target_price_min_per_unit", precision = 12, scale = 2)
    private BigDecimal targetPriceMinPerUnit;

    @Column(name = "target_price_max_per_unit", precision = 12, scale = 2)
    private BigDecimal targetPriceMaxPerUnit;

    @Column(name = "minimum_acceptable_quantity", precision = 14, scale = 3)
    private BigDecimal minimumAcceptableQuantity;

    @Column(name = "price_preference", length = 24)
    private String pricePreference;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Enumerated(EnumType.STRING)
    @Column(name = "min_quality", length = 20)
    private QualityGrade minQuality;

    @Enumerated(EnumType.STRING)
    @Column(name = "max_quality", length = 20)
    private QualityGrade maxQuality;

    @Column(name = "delivery_location", length = 500)
    private String deliveryLocation;

    @Column(name = "required_by")
    private LocalDate requiredBy;

    @Column(name = "delivery_from")
    private LocalDate deliveryFrom;

    @Column(name = "delivery_address", length = 1000)
    private String deliveryAddress;

    @Column(name = "delivery_instructions", length = 1000)
    private String deliveryInstructions;

    @Column(name = "delivery_window", length = 100)
    private String deliveryWindow;

    @Column(name = "variety_preference", length = 120)
    private String varietyPreference;

    @Column(name = "packaging_requirements", length = 300)
    private String packagingRequirements;

    @Column(name = "quality_specifications", length = 1000)
    private String qualitySpecifications;

    @Column(name = "moisture_max_percent", precision = 5, scale = 2)
    private BigDecimal moistureMaxPercent;

    @Column(name = "quality_inspection_required", nullable = false)
    private Boolean qualityInspectionRequired = false;

    @Column(name = "buyer_notes", columnDefinition = "TEXT")
    private String buyerNotes;

    @Column(name = "delivery_or_pickup_mode", length = 40)
    private String deliveryOrPickupMode;

    @Column(name = "expires_at")
    private LocalDate expiresAt;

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

    public BigDecimal getTargetPriceMinPerUnit() {
        return targetPriceMinPerUnit;
    }

    public void setTargetPriceMinPerUnit(BigDecimal targetPriceMinPerUnit) {
        this.targetPriceMinPerUnit = targetPriceMinPerUnit;
    }

    public BigDecimal getTargetPriceMaxPerUnit() {
        return targetPriceMaxPerUnit;
    }

    public void setTargetPriceMaxPerUnit(BigDecimal targetPriceMaxPerUnit) {
        this.targetPriceMaxPerUnit = targetPriceMaxPerUnit;
    }

    public BigDecimal getMinimumAcceptableQuantity() {
        return minimumAcceptableQuantity;
    }

    public void setMinimumAcceptableQuantity(BigDecimal minimumAcceptableQuantity) {
        this.minimumAcceptableQuantity = minimumAcceptableQuantity;
    }

    public String getPricePreference() {
        return pricePreference;
    }

    public void setPricePreference(String pricePreference) {
        this.pricePreference = pricePreference;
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

    public LocalDate getDeliveryFrom() {
        return deliveryFrom;
    }

    public void setDeliveryFrom(LocalDate deliveryFrom) {
        this.deliveryFrom = deliveryFrom;
    }

    public String getDeliveryAddress() {
        return deliveryAddress;
    }

    public void setDeliveryAddress(String deliveryAddress) {
        this.deliveryAddress = deliveryAddress;
    }

    public String getDeliveryInstructions() {
        return deliveryInstructions;
    }

    public void setDeliveryInstructions(String deliveryInstructions) {
        this.deliveryInstructions = deliveryInstructions;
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

    public String getVarietyPreference() {
        return varietyPreference;
    }

    public void setVarietyPreference(String varietyPreference) {
        this.varietyPreference = varietyPreference;
    }

    public String getPackagingRequirements() {
        return packagingRequirements;
    }

    public void setPackagingRequirements(String packagingRequirements) {
        this.packagingRequirements = packagingRequirements;
    }

    public String getQualitySpecifications() {
        return qualitySpecifications;
    }

    public void setQualitySpecifications(String qualitySpecifications) {
        this.qualitySpecifications = qualitySpecifications;
    }

    public BigDecimal getMoistureMaxPercent() {
        return moistureMaxPercent;
    }

    public void setMoistureMaxPercent(BigDecimal moistureMaxPercent) {
        this.moistureMaxPercent = moistureMaxPercent;
    }

    public Boolean getQualityInspectionRequired() {
        return qualityInspectionRequired;
    }

    public void setQualityInspectionRequired(Boolean qualityInspectionRequired) {
        this.qualityInspectionRequired = qualityInspectionRequired;
    }

    public String getBuyerNotes() {
        return buyerNotes;
    }

    public void setBuyerNotes(String buyerNotes) {
        this.buyerNotes = buyerNotes;
    }

    public String getDeliveryOrPickupMode() {
        return deliveryOrPickupMode;
    }

    public void setDeliveryOrPickupMode(String deliveryOrPickupMode) {
        this.deliveryOrPickupMode = deliveryOrPickupMode;
    }

    public LocalDate getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDate expiresAt) {
        this.expiresAt = expiresAt;
    }
}
