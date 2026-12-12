package com.kisannexus.farmers;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
    name = "farms",
    indexes = {
        @Index(name = "idx_farms_farmer_id", columnList = "farmer_id"),
        @Index(name = "idx_farms_farmer_status", columnList = "farmer_id, registration_status")
    }
)
public class FarmerFarm {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "farmer_id", nullable = false)
    private Farmer farmer;

    @Column(name = "farm_name", nullable = false, length = 150)
    private String farmName;

    @Column(name = "farm_address", length = 500)
    private String farmAddress;

    @Column(name = "village", length = 120)
    private String village;

    @Column(name = "taluka", length = 120)
    private String taluka;

    @Column(name = "district", length = 120)
    private String district;

    @Column(name = "state", length = 120)
    private String state;

    @Column(name = "pin_code", length = 12)
    private String pinCode;

    @Column(name = "total_area", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalArea;

    @Column(name = "cultivated_area", precision = 10, scale = 2)
    private BigDecimal cultivatedArea;

    @Column(name = "available_area", precision = 10, scale = 2)
    private BigDecimal availableArea;

    @Column(name = "area_unit", nullable = false, length = 20)
    private String areaUnit = "ACRE";

    @Column(name = "ownership_type", nullable = false, length = 30)
    private String ownershipType = "OWNED";

    @Column(name = "survey_number", length = 100)
    private String surveyNumber;

    @Column(name = "lease_details", length = 500)
    private String leaseDetails;

    @Column(name = "latitude", precision = 10, scale = 7)
    private BigDecimal latitude;

    @Column(name = "longitude", precision = 10, scale = 7)
    private BigDecimal longitude;

    @Column(name = "location_accuracy_meters")
    private Integer locationAccuracyMeters;

    @Column(name = "location_updated_at")
    private Instant locationUpdatedAt;

    @Column(name = "irrigation_available", nullable = false)
    private Boolean irrigationAvailable = false;

    @Column(name = "water_source", length = 40)
    private String waterSource;

    @Column(name = "irrigation_type", length = 40)
    private String irrigationType;

    @Column(name = "storage_facilities", length = 300)
    private String storageFacilities;

    @Column(name = "farm_equipment", length = 300)
    private String farmEquipment;

    @Column(name = "protected_cultivation", nullable = false)
    private Boolean protectedCultivation = false;

    @Column(name = "infrastructure_notes", length = 500)
    private String infrastructureNotes;

    @Column(name = "registration_status", nullable = false, length = 20)
    private String registrationStatus = "ACTIVE";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public FarmerFarm() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (areaUnit == null || areaUnit.isBlank()) areaUnit = "ACRE";
        if (ownershipType == null || ownershipType.isBlank()) ownershipType = "OWNED";
        if (irrigationAvailable == null) irrigationAvailable = false;
        if (protectedCultivation == null) protectedCultivation = false;
        if (registrationStatus == null || registrationStatus.isBlank()) registrationStatus = "ACTIVE";
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Farmer getFarmer() { return farmer; }
    public void setFarmer(Farmer farmer) { this.farmer = farmer; }
    public String getFarmName() { return farmName; }
    public void setFarmName(String farmName) { this.farmName = farmName; }
    public String getFarmAddress() { return farmAddress; }
    public void setFarmAddress(String farmAddress) { this.farmAddress = farmAddress; }
    public String getVillage() { return village; }
    public void setVillage(String village) { this.village = village; }
    public String getTaluka() { return taluka; }
    public void setTaluka(String taluka) { this.taluka = taluka; }
    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public String getPinCode() { return pinCode; }
    public void setPinCode(String pinCode) { this.pinCode = pinCode; }
    public BigDecimal getTotalArea() { return totalArea; }
    public void setTotalArea(BigDecimal totalArea) { this.totalArea = totalArea; }
    public BigDecimal getCultivatedArea() { return cultivatedArea; }
    public void setCultivatedArea(BigDecimal cultivatedArea) { this.cultivatedArea = cultivatedArea; }
    public BigDecimal getAvailableArea() { return availableArea; }
    public void setAvailableArea(BigDecimal availableArea) { this.availableArea = availableArea; }
    public String getAreaUnit() { return areaUnit; }
    public void setAreaUnit(String areaUnit) { this.areaUnit = areaUnit; }
    public String getOwnershipType() { return ownershipType; }
    public void setOwnershipType(String ownershipType) { this.ownershipType = ownershipType; }
    public String getSurveyNumber() { return surveyNumber; }
    public void setSurveyNumber(String surveyNumber) { this.surveyNumber = surveyNumber; }
    public String getLeaseDetails() { return leaseDetails; }
    public void setLeaseDetails(String leaseDetails) { this.leaseDetails = leaseDetails; }
    public BigDecimal getLatitude() { return latitude; }
    public void setLatitude(BigDecimal latitude) { this.latitude = latitude; }
    public BigDecimal getLongitude() { return longitude; }
    public void setLongitude(BigDecimal longitude) { this.longitude = longitude; }
    public Integer getLocationAccuracyMeters() { return locationAccuracyMeters; }
    public void setLocationAccuracyMeters(Integer locationAccuracyMeters) { this.locationAccuracyMeters = locationAccuracyMeters; }
    public Instant getLocationUpdatedAt() { return locationUpdatedAt; }
    public void setLocationUpdatedAt(Instant locationUpdatedAt) { this.locationUpdatedAt = locationUpdatedAt; }
    public Boolean getIrrigationAvailable() { return irrigationAvailable; }
    public void setIrrigationAvailable(Boolean irrigationAvailable) { this.irrigationAvailable = irrigationAvailable; }
    public String getWaterSource() { return waterSource; }
    public void setWaterSource(String waterSource) { this.waterSource = waterSource; }
    public String getIrrigationType() { return irrigationType; }
    public void setIrrigationType(String irrigationType) { this.irrigationType = irrigationType; }
    public String getStorageFacilities() { return storageFacilities; }
    public void setStorageFacilities(String storageFacilities) { this.storageFacilities = storageFacilities; }
    public String getFarmEquipment() { return farmEquipment; }
    public void setFarmEquipment(String farmEquipment) { this.farmEquipment = farmEquipment; }
    public Boolean getProtectedCultivation() { return protectedCultivation; }
    public void setProtectedCultivation(Boolean protectedCultivation) { this.protectedCultivation = protectedCultivation; }
    public String getInfrastructureNotes() { return infrastructureNotes; }
    public void setInfrastructureNotes(String infrastructureNotes) { this.infrastructureNotes = infrastructureNotes; }
    public String getRegistrationStatus() { return registrationStatus; }
    public void setRegistrationStatus(String registrationStatus) { this.registrationStatus = registrationStatus; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
