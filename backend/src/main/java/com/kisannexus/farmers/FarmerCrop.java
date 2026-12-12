package com.kisannexus.farmers;

import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.products.Product;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
    name = "farmer_crops",
    indexes = {
        @Index(name = "idx_farmer_crops_farmer_id", columnList = "farmer_id"),
        @Index(name = "idx_farmer_crops_farm_id", columnList = "farm_id"),
        @Index(name = "idx_farmer_crops_status", columnList = "farmer_id, crop_status")
    }
)
public class FarmerCrop {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "farmer_id", nullable = false)
    private Farmer farmer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "farm_id")
    private FarmerFarm farm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(name = "crop_name", nullable = false, length = 150)
    private String cropName;

    @Column(name = "crop_variety", length = 120)
    private String cropVariety;

    @Column(name = "plot_reference", length = 100)
    private String plotReference;

    @Column(name = "season", nullable = false, length = 30)
    private String season;

    @Column(name = "cultivated_area", precision = 10, scale = 2)
    private BigDecimal cultivatedArea;

    @Column(name = "area_unit", length = 20)
    private String areaUnit = "ACRE";

    @Column(name = "sowing_date")
    private LocalDate sowingDate;

    @Column(name = "expected_harvest_date")
    private LocalDate expectedHarvestDate;

    @Column(name = "actual_harvest_date")
    private LocalDate actualHarvestDate;

    @Column(name = "growth_stage", nullable = false, length = 30)
    private String growthStage = "PLANNED";

    @Column(name = "crop_status", nullable = false, length = 30)
    private String cropStatus = "PLANNED";

    @Column(name = "irrigation_method", length = 60)
    private String irrigationMethod;

    @Column(name = "harvested_quantity", precision = 14, scale = 3)
    private BigDecimal harvestedQuantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "harvest_quantity_unit", length = 20)
    private QuantityUnit harvestQuantityUnit;

    @Column(name = "harvest_status", nullable = false, length = 30)
    private String harvestStatus = "PENDING";

    @Column(name = "fertilizer_notes", length = 500)
    private String fertilizerNotes;

    @Column(name = "pest_disease_notes", length = 500)
    private String pestDiseaseNotes;

    @Column(name = "notes", length = 1000)
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public FarmerCrop() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (areaUnit == null || areaUnit.isBlank()) areaUnit = "ACRE";
        if (growthStage == null || growthStage.isBlank()) growthStage = "PLANNED";
        if (cropStatus == null || cropStatus.isBlank()) cropStatus = "PLANNED";
        if (harvestStatus == null || harvestStatus.isBlank()) harvestStatus = "PENDING";
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Farmer getFarmer() { return farmer; }
    public void setFarmer(Farmer farmer) { this.farmer = farmer; }
    public FarmerFarm getFarm() { return farm; }
    public void setFarm(FarmerFarm farm) { this.farm = farm; }
    public Product getProduct() { return product; }
    public void setProduct(Product product) { this.product = product; }
    public String getCropName() { return cropName; }
    public void setCropName(String cropName) { this.cropName = cropName; }
    public String getCropVariety() { return cropVariety; }
    public void setCropVariety(String cropVariety) { this.cropVariety = cropVariety; }
    public String getPlotReference() { return plotReference; }
    public void setPlotReference(String plotReference) { this.plotReference = plotReference; }
    public String getSeason() { return season; }
    public void setSeason(String season) { this.season = season; }
    public BigDecimal getCultivatedArea() { return cultivatedArea; }
    public void setCultivatedArea(BigDecimal cultivatedArea) { this.cultivatedArea = cultivatedArea; }
    public String getAreaUnit() { return areaUnit; }
    public void setAreaUnit(String areaUnit) { this.areaUnit = areaUnit; }
    public LocalDate getSowingDate() { return sowingDate; }
    public void setSowingDate(LocalDate sowingDate) { this.sowingDate = sowingDate; }
    public LocalDate getExpectedHarvestDate() { return expectedHarvestDate; }
    public void setExpectedHarvestDate(LocalDate expectedHarvestDate) { this.expectedHarvestDate = expectedHarvestDate; }
    public LocalDate getActualHarvestDate() { return actualHarvestDate; }
    public void setActualHarvestDate(LocalDate actualHarvestDate) { this.actualHarvestDate = actualHarvestDate; }
    public String getGrowthStage() { return growthStage; }
    public void setGrowthStage(String growthStage) { this.growthStage = growthStage; }
    public String getCropStatus() { return cropStatus; }
    public void setCropStatus(String cropStatus) { this.cropStatus = cropStatus; }
    public String getIrrigationMethod() { return irrigationMethod; }
    public void setIrrigationMethod(String irrigationMethod) { this.irrigationMethod = irrigationMethod; }
    public BigDecimal getHarvestedQuantity() { return harvestedQuantity; }
    public void setHarvestedQuantity(BigDecimal harvestedQuantity) { this.harvestedQuantity = harvestedQuantity; }
    public QuantityUnit getHarvestQuantityUnit() { return harvestQuantityUnit; }
    public void setHarvestQuantityUnit(QuantityUnit harvestQuantityUnit) { this.harvestQuantityUnit = harvestQuantityUnit; }
    public String getHarvestStatus() { return harvestStatus; }
    public void setHarvestStatus(String harvestStatus) { this.harvestStatus = harvestStatus; }
    public String getFertilizerNotes() { return fertilizerNotes; }
    public void setFertilizerNotes(String fertilizerNotes) { this.fertilizerNotes = fertilizerNotes; }
    public String getPestDiseaseNotes() { return pestDiseaseNotes; }
    public void setPestDiseaseNotes(String pestDiseaseNotes) { this.pestDiseaseNotes = pestDiseaseNotes; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
