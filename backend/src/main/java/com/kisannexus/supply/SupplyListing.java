package com.kisannexus.supply;

import com.kisannexus.common.enums.InspectionStatus;
import com.kisannexus.common.enums.QualityGrade;
import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.common.enums.SupplyEvidenceStatus;
import com.kisannexus.common.enums.SupplyStatus;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.FarmerCrop;
import com.kisannexus.farmers.FarmerFarm;
import com.kisannexus.products.Product;
import org.hibernate.annotations.Formula;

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

    @Column(name = "quantity_available", nullable = false, precision = 14, scale = 3)
    private BigDecimal quantityAvailable;

    @Column(name = "quantity_reserved", nullable = false, precision = 14, scale = 3)
    private BigDecimal quantityReserved = BigDecimal.ZERO;

    @Formula("quantity_available - quantity_reserved")
    private BigDecimal marketplaceUnreservedQuantity;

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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "farm_id")
    private FarmerFarm farm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "crop_id")
    private FarmerCrop crop;

    @Column(name = "plot_reference", length = 100)
    private String plotReference;

    @Column(name = "crop_variety", length = 120)
    private String cropVariety;

    @Column(name = "packaging_details", length = 250)
    private String packagingDetails;

    @Column(name = "description", length = 1500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 40)
    private SupplyEvidenceStatus verificationStatus = SupplyEvidenceStatus.NOT_SUBMITTED;

    @Enumerated(EnumType.STRING)
    @Column(name = "inspection_status", nullable = false, length = 40)
    private InspectionStatus inspectionStatus = InspectionStatus.NOT_INSPECTED;

    @Column(name = "evidence_remarks", length = 500)
    private String evidenceRemarks;

    @Column(name = "verified_at")
    private Instant verifiedAt;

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
        if (verificationStatus == null) {
            verificationStatus = SupplyEvidenceStatus.NOT_SUBMITTED;
        }
        if (inspectionStatus == null) {
            inspectionStatus = InspectionStatus.NOT_INSPECTED;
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

    public FarmerFarm getFarm() { return farm; }
    public void setFarm(FarmerFarm farm) { this.farm = farm; }
    public FarmerCrop getCrop() { return crop; }
    public void setCrop(FarmerCrop crop) { this.crop = crop; }
    public String getPlotReference() { return plotReference; }
    public void setPlotReference(String plotReference) { this.plotReference = plotReference; }
    public String getCropVariety() { return cropVariety; }
    public void setCropVariety(String cropVariety) { this.cropVariety = cropVariety; }
    public String getPackagingDetails() { return packagingDetails; }
    public void setPackagingDetails(String packagingDetails) { this.packagingDetails = packagingDetails; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public SupplyEvidenceStatus getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(SupplyEvidenceStatus verificationStatus) { this.verificationStatus = verificationStatus; }
    public InspectionStatus getInspectionStatus() { return inspectionStatus; }
    public void setInspectionStatus(InspectionStatus inspectionStatus) { this.inspectionStatus = inspectionStatus; }
    public String getEvidenceRemarks() { return evidenceRemarks; }
    public void setEvidenceRemarks(String evidenceRemarks) { this.evidenceRemarks = evidenceRemarks; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(Instant verifiedAt) { this.verifiedAt = verifiedAt; }
}
