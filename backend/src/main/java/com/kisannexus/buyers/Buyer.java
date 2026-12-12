package com.kisannexus.buyers;

import com.kisannexus.common.enums.BuyerType;
import com.kisannexus.common.enums.QualityGrade;
import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.common.enums.VerificationStatus;
import com.kisannexus.users.RoleAccount;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
    name = "buyers",
    indexes = {
        @Index(name = "idx_buyers_verification_status", columnList = "verification_status")
    }
)
public class Buyer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "role_account_id", nullable = false, unique = true)
    private RoleAccount roleAccount;

    @Column(nullable = false, length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "buyer_type", length = 30)
    private BuyerType buyerType;

    @Column(name = "organization_name", length = 150)
    private String organizationName;

    @Column(name = "billing_address", length = 500)
    private String billingAddress;

    @Column(name = "delivery_location", length = 500)
    private String deliveryLocation;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 20)
    private VerificationStatus verificationStatus = VerificationStatus.PENDING;

    @Column(name = "business_description", length = 1000)
    private String businessDescription;

    @Column(name = "registered_location", length = 255)
    private String registeredLocation;

    @Column(name = "preferred_varieties", length = 300)
    private String preferredVarieties;

    @Column(name = "min_order_quantity", precision = 14, scale = 3)
    private BigDecimal minOrderQuantity;

    @Column(name = "max_order_quantity", precision = 14, scale = 3)
    private BigDecimal maxOrderQuantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "quantity_unit", length = 20)
    private QuantityUnit quantityUnit;

    @Enumerated(EnumType.STRING)
    @Column(name = "expected_quality", length = 20)
    private QualityGrade expectedQuality;

    @Column(name = "purchasing_frequency", length = 60)
    private String purchasingFrequency;

    @Column(name = "delivery_preference", length = 40)
    private String deliveryPreference;

    @Column(name = "profile_public", nullable = false)
    private Boolean profilePublic = Boolean.TRUE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Buyer() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (verificationStatus == null) {
            verificationStatus = VerificationStatus.PENDING;
        }
        if (profilePublic == null) {
            profilePublic = Boolean.TRUE;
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

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public BuyerType getBuyerType() {
        return buyerType;
    }

    public void setBuyerType(BuyerType buyerType) {
        this.buyerType = buyerType;
    }

    public String getOrganizationName() {
        return organizationName;
    }

    public void setOrganizationName(String organizationName) {
        this.organizationName = organizationName;
    }

    public String getBillingAddress() {
        return billingAddress;
    }

    public void setBillingAddress(String billingAddress) {
        this.billingAddress = billingAddress;
    }

    public String getDeliveryLocation() {
        return deliveryLocation;
    }

    public void setDeliveryLocation(String deliveryLocation) {
        this.deliveryLocation = deliveryLocation;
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

    public String getBusinessDescription() {
        return businessDescription;
    }

    public void setBusinessDescription(String businessDescription) {
        this.businessDescription = businessDescription;
    }

    public String getRegisteredLocation() {
        return registeredLocation;
    }

    public void setRegisteredLocation(String registeredLocation) {
        this.registeredLocation = registeredLocation;
    }

    public String getPreferredVarieties() {
        return preferredVarieties;
    }

    public void setPreferredVarieties(String preferredVarieties) {
        this.preferredVarieties = preferredVarieties;
    }

    public BigDecimal getMinOrderQuantity() {
        return minOrderQuantity;
    }

    public void setMinOrderQuantity(BigDecimal minOrderQuantity) {
        this.minOrderQuantity = minOrderQuantity;
    }

    public BigDecimal getMaxOrderQuantity() {
        return maxOrderQuantity;
    }

    public void setMaxOrderQuantity(BigDecimal maxOrderQuantity) {
        this.maxOrderQuantity = maxOrderQuantity;
    }

    public QuantityUnit getQuantityUnit() {
        return quantityUnit;
    }

    public void setQuantityUnit(QuantityUnit quantityUnit) {
        this.quantityUnit = quantityUnit;
    }

    public QualityGrade getExpectedQuality() {
        return expectedQuality;
    }

    public void setExpectedQuality(QualityGrade expectedQuality) {
        this.expectedQuality = expectedQuality;
    }

    public String getPurchasingFrequency() {
        return purchasingFrequency;
    }

    public void setPurchasingFrequency(String purchasingFrequency) {
        this.purchasingFrequency = purchasingFrequency;
    }

    public String getDeliveryPreference() {
        return deliveryPreference;
    }

    public void setDeliveryPreference(String deliveryPreference) {
        this.deliveryPreference = deliveryPreference;
    }

    public Boolean getProfilePublic() {
        return profilePublic;
    }

    public void setProfilePublic(Boolean profilePublic) {
        this.profilePublic = profilePublic;
    }
}