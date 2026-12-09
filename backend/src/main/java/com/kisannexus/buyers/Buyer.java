package com.kisannexus.buyers;

// Commented by agent, reason: Buyer profile now links to RoleAccount instead of User directly
// import com.kisannexus.users.User;
// import jakarta.persistence.*;
// End commented by agent
import com.kisannexus.common.enums.BuyerType;
import com.kisannexus.common.enums.VerificationStatus;
import com.kisannexus.users.RoleAccount;
import jakarta.persistence.*;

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

// Commented by agent, reason: Replaced direct user FK with roleAccount FK and added buyerType, billingAddress, verificationStatus, and timestamps
//     @OneToOne(optional = false)
//     @JoinColumn(name = "user_id", nullable = false, unique = true)
//     private User user;
// 
//     @Column(nullable = false, length = 150)
//     private String name;
// 
//     @Column(length = 150)
//     private String organizationName;
// 
//     @Column(length = 500)
//     private String deliveryLocation;
// End commented by agent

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
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

// Commented by agent, reason: Replaced User getter/setter with RoleAccount
//     public User getUser() {
//         return user;
//     }
// 
//     public void setUser(User user) {
//         this.user = user;
//     }
// End commented by agent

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
}