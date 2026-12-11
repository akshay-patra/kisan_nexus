package com.kisannexus.authentication.dto;

import com.kisannexus.common.enums.BuyerType;
import com.kisannexus.common.enums.FarmingType;
import com.kisannexus.common.enums.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public class RegisterRequest {

    @NotBlank(message = "Full name is required")
    @Size(max = 150, message = "Full name must not exceed 150 characters")
    private String fullName;

// Commented by agent, reason: Widened mobileNumber max length to 20 for E.164 format
//     @NotBlank(message = "Mobile number is required")
//     @Size(max = 15, message = "Mobile number must not exceed 15 characters")
//     private String mobileNumber;
// End commented by agent

    @NotBlank(message = "Mobile number is required")
    @Size(max = 20, message = "Mobile number must not exceed 20 characters")
    private String mobileNumber;

    @Email(message = "Invalid email format")
    @Size(max = 255, message = "Email must not exceed 255 characters")
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 100, message = "Password must be between 8 and 100 characters")
    private String password;

    @Size(max = 500, message = "Location must not exceed 500 characters")
    private String location;

    @NotNull(message = "Role is required")
    private UserRole role;

    @Size(max = 5, message = "Preferred language must be en, hi, or mr")
    private String preferredLanguage;

    private BigDecimal farmSize;

    @Size(max = 20, message = "Farm size unit must not exceed 20 characters")
    private String farmSizeUnit;

    private FarmingType farmingType;

    private BuyerType buyerType;

    @Size(max = 150, message = "Organization name must not exceed 150 characters")
    private String organizationName;

    @Size(max = 500, message = "Billing address must not exceed 500 characters")
    private String billingAddress;

    @Size(max = 150, message = "FPO name must not exceed 150 characters")
    private String fpoName;

    @Size(max = 100, message = "FPO registration number must not exceed 100 characters")
    private String fpoRegistrationNumber;

    @Size(max = 255, message = "Operating area must not exceed 255 characters")
    private String operatingArea;

    public RegisterRequest() {
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getMobileNumber() {
        return mobileNumber;
    }

    public void setMobileNumber(String mobileNumber) {
        this.mobileNumber = mobileNumber;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public UserRole getRole() {
        return role;
    }

    public void setRole(UserRole role) {
        this.role = role;
    }

    public String getPreferredLanguage() {
        return preferredLanguage;
    }

    public void setPreferredLanguage(String preferredLanguage) {
        this.preferredLanguage = preferredLanguage;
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

    public FarmingType getFarmingType() {
        return farmingType;
    }

    public void setFarmingType(FarmingType farmingType) {
        this.farmingType = farmingType;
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

    public String getFpoName() {
        return fpoName;
    }

    public void setFpoName(String fpoName) {
        this.fpoName = fpoName;
    }

    public String getFpoRegistrationNumber() {
        return fpoRegistrationNumber;
    }

    public void setFpoRegistrationNumber(String fpoRegistrationNumber) {
        this.fpoRegistrationNumber = fpoRegistrationNumber;
    }

    public String getOperatingArea() {
        return operatingArea;
    }

    public void setOperatingArea(String operatingArea) {
        this.operatingArea = operatingArea;
    }
}