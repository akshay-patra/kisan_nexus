package com.kisannexus.buyers;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
    name = "buyer_delivery_addresses",
    indexes = {
        @Index(name = "idx_buyer_delivery_addresses_buyer", columnList = "buyer_id, is_default, updated_at")
    }
)
public class BuyerDeliveryAddress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "buyer_id", nullable = false)
    private Buyer buyer;

    @Column(nullable = false, length = 80)
    private String label;

    @Column(name = "contact_person", nullable = false, length = 150)
    private String contactPerson;

    @Column(name = "phone_number", nullable = false, length = 25)
    private String phoneNumber;

    @Column(name = "building_premises", length = 200)
    private String buildingPremises;

    @Column(name = "street_locality", length = 200)
    private String streetLocality;

    @Column(name = "city_town_village", nullable = false, length = 120)
    private String cityTownVillage;

    @Column(length = 120)
    private String district;

    @Column(nullable = false, length = 120)
    private String state;

    @Column(name = "pin_code", nullable = false, length = 12)
    private String pinCode;

    @Column(nullable = false, length = 80)
    private String country = "India";

    @Column(name = "delivery_instructions", length = 500)
    private String deliveryInstructions;

    @Column(name = "is_default", nullable = false)
    private Boolean isDefault = Boolean.FALSE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (country == null || country.isBlank()) {
            country = "India";
        }
        if (isDefault == null) {
            isDefault = Boolean.FALSE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Buyer getBuyer() { return buyer; }
    public void setBuyer(Buyer buyer) { this.buyer = buyer; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public String getContactPerson() { return contactPerson; }
    public void setContactPerson(String contactPerson) { this.contactPerson = contactPerson; }
    public String getPhoneNumber() { return phoneNumber; }
    public void setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; }
    public String getBuildingPremises() { return buildingPremises; }
    public void setBuildingPremises(String buildingPremises) { this.buildingPremises = buildingPremises; }
    public String getStreetLocality() { return streetLocality; }
    public void setStreetLocality(String streetLocality) { this.streetLocality = streetLocality; }
    public String getCityTownVillage() { return cityTownVillage; }
    public void setCityTownVillage(String cityTownVillage) { this.cityTownVillage = cityTownVillage; }
    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public String getPinCode() { return pinCode; }
    public void setPinCode(String pinCode) { this.pinCode = pinCode; }
    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }
    public String getDeliveryInstructions() { return deliveryInstructions; }
    public void setDeliveryInstructions(String deliveryInstructions) { this.deliveryInstructions = deliveryInstructions; }
    public Boolean getIsDefault() { return isDefault; }
    public void setIsDefault(Boolean isDefault) { this.isDefault = isDefault; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
