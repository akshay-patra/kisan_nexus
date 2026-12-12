package com.kisannexus.farmers;

import com.kisannexus.common.enums.FarmingType;
import com.kisannexus.common.enums.VerificationStatus;
import com.kisannexus.users.RoleAccount;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
    name = "farmers",
    indexes = {
        @Index(name = "idx_farmers_verification_status", columnList = "verification_status")
    }
)
public class Farmer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "role_account_id", nullable = false, unique = true)
    private RoleAccount roleAccount;

    @Column(name = "farm_size", precision = 10, scale = 2)
    private BigDecimal farmSize;

    @Column(name = "farm_size_unit", length = 20)
    private String farmSizeUnit = "ACRE";

    @Column(name = "farm_location", length = 500)
    private String farmLocation;

    @Enumerated(EnumType.STRING)
    @Column(name = "farming_type", length = 30)
    private FarmingType farmingType;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 20)
    private VerificationStatus verificationStatus = VerificationStatus.PENDING;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(name = "gender", length = 30)
    private String gender;

    @Column(name = "profile_photo_storage_key", length = 500)
    private String profilePhotoStorageKey;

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

    @Column(name = "residential_address", length = 500)
    private String residentialAddress;

    @Column(name = "communication_address", length = 500)
    private String communicationAddress;

    @Column(name = "contact_preference", length = 30)
    private String contactPreference;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Farmer() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (verificationStatus == null) {
            verificationStatus = VerificationStatus.PENDING;
        }
        if (farmSizeUnit == null) {
            farmSizeUnit = "ACRE";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public RoleAccount getRoleAccount() {
        return roleAccount;
    }

    public void setRoleAccount(RoleAccount roleAccount) {
        this.roleAccount = roleAccount;
    }

    public BigDecimal getFarmSize() {
        return farmSize;
    }

    public void setFarmSize(BigDecimal farmSize) {
        this.farmSize = farmSize;
    }

    public String getFarmSizeUnit() {
        return farmSizeUnit;
    }

    public void setFarmSizeUnit(String farmSizeUnit) {
        this.farmSizeUnit = farmSizeUnit;
    }

    public String getFarmLocation() {
        return farmLocation;
    }

    public void setFarmLocation(String farmLocation) {
        this.farmLocation = farmLocation;
    }

    public FarmingType getFarmingType() {
        return farmingType;
    }

    public void setFarmingType(FarmingType farmingType) {
        this.farmingType = farmingType;
    }

    public VerificationStatus getVerificationStatus() {
        return verificationStatus;
    }

    public void setVerificationStatus(VerificationStatus verificationStatus) {
        this.verificationStatus = verificationStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(LocalDate dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public String getProfilePhotoStorageKey() {
        return profilePhotoStorageKey;
    }

    public void setProfilePhotoStorageKey(String profilePhotoStorageKey) {
        this.profilePhotoStorageKey = profilePhotoStorageKey;
    }

    public String getVillage() {
        return village;
    }

    public void setVillage(String village) {
        this.village = village;
    }

    public String getTaluka() {
        return taluka;
    }

    public void setTaluka(String taluka) {
        this.taluka = taluka;
    }

    public String getDistrict() {
        return district;
    }

    public void setDistrict(String district) {
        this.district = district;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public String getPinCode() {
        return pinCode;
    }

    public void setPinCode(String pinCode) {
        this.pinCode = pinCode;
    }

    public String getResidentialAddress() {
        return residentialAddress;
    }

    public void setResidentialAddress(String residentialAddress) {
        this.residentialAddress = residentialAddress;
    }

    public String getCommunicationAddress() {
        return communicationAddress;
    }

    public void setCommunicationAddress(String communicationAddress) {
        this.communicationAddress = communicationAddress;
    }

    public String getContactPreference() {
        return contactPreference;
    }

    public void setContactPreference(String contactPreference) {
        this.contactPreference = contactPreference;
    }
}