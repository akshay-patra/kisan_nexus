package com.kisannexus.fpos;

// Commented by agent, reason: Decoupled FPO organization from 1:1 User FK; people link to FPOs through FpoMember and RoleAccount
// import com.kisannexus.users.User;
// import jakarta.persistence.*;
// End commented by agent
import com.kisannexus.common.enums.VerificationStatus;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
    name = "fpos",
    indexes = {
        @Index(name = "idx_fpos_verification_status", columnList = "verification_status")
    }
)
public class Fpo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

// Commented by agent, reason: Removed 1:1 user_id ownership from FPO organization; added operatingArea, verificationStatus, and timestamps
//     @OneToOne(optional = false)
//     @JoinColumn(name = "user_id", nullable = false, unique = true)
//     private User user;
// 
//     @Column(nullable = false, length = 150)
//     private String fpoName;
// 
//     @Column(unique = true, length = 100)
//     private String registrationNumber;
// 
//     @Column(length = 500)
//     private String location;
// End commented by agent

    @Column(name = "fpo_name", nullable = false, length = 150)
    private String fpoName;

    @Column(name = "registration_number", unique = true, length = 100)
    private String registrationNumber;

    @Column(length = 500)
    private String location;

    @Column(name = "operating_area", length = 255)
    private String operatingArea;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 20)
    private VerificationStatus verificationStatus = VerificationStatus.PENDING;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Fpo() {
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

// Commented by agent, reason: Removed 1:1 user getter/setter from Fpo; membership is managed via FpoMember
//     public User getUser() {
//         return user;
//     }
// 
//     public void setUser(User user) {
//         this.user = user;
//     }
// End commented by agent

    public String getFpoName() {
        return fpoName;
    }

    public void setFpoName(String fpoName) {
        this.fpoName = fpoName;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public void setRegistrationNumber(String registrationNumber) {
        this.registrationNumber = registrationNumber;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getOperatingArea() {
        return operatingArea;
    }

    public void setOperatingArea(String operatingArea) {
        this.operatingArea = operatingArea;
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