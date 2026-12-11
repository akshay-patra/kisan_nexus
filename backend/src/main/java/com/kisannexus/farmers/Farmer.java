package com.kisannexus.farmers;

// Commented by agent, reason: Farmer profile now links to RoleAccount instead of User directly, and uses BigDecimal/enums/Instant
// import com.kisannexus.users.User;
// import jakarta.persistence.*;
// End commented by agent
import com.kisannexus.common.enums.FarmingType;
import com.kisannexus.common.enums.VerificationStatus;
import com.kisannexus.users.RoleAccount;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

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

// Commented by agent, reason: Replaced direct user FK and Double farmSizeAcres with roleAccount FK, BigDecimal farmSize, farmSizeUnit, farmingType, verificationStatus, and timestamps
//     @OneToOne(optional = false)
//     @JoinColumn(name = "user_id", nullable = false, unique = true)
//     private User user;
// 
//     @Column
//     private Double farmSizeAcres;
// 
//     @Column(length = 500)
//     private String farmLocation;
// End commented by agent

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

// Commented by agent, reason: Replaced User getter/setter and Double farmSizeAcres with RoleAccount and BigDecimal farmSize
//     public User getUser() {
//         return user;
//     }
// 
//     public void setUser(User user) {
//         this.user = user;
//     }
// 
//     public Double getFarmSizeAcres() {
//         return farmSizeAcres;
//     }
// 
//     public void setFarmSizeAcres(Double farmSizeAcres) {
//         this.farmSizeAcres = farmSizeAcres;
//     }
// End commented by agent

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
}