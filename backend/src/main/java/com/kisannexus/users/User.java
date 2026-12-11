package com.kisannexus.users;

// Commented by agent, reason: Moved role to RoleAccount entity; replaced UserRole and LocalDateTime with IdentityStatus and Instant
// import com.kisannexus.common.enums.UserRole;
// import jakarta.persistence.*;
// 
// import java.time.LocalDateTime;
// End commented by agent
import com.kisannexus.common.enums.IdentityStatus;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
    name = "users",
    indexes = {
        @Index(name = "idx_users_identity_status", columnList = "identity_status")
    }
)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String fullName;

    @Column(name = "mobile_number", nullable = false, unique = true, length = 20)
    private String mobileNumber;

// Commented by agent, reason: Moved email, role, location, active, and emailVerified off shared User identity into RoleAccount and profile tables; replaced active with identityStatus
//     @Column(unique = true, length = 255)
//     private String email;
// 
//     @Column(nullable = false, length = 255)
//     private String passwordHash;
// 
//     @Enumerated(EnumType.STRING)
//     @Column(nullable = false, length = 20)
//     private UserRole role;
// 
//     @Column(length = 500)
//     private String location;
// 
//     @Column(nullable = false)
//     private Boolean active = true;
// 
//     @Column(nullable = false)
//     private Boolean mobileVerified = false;
// 
//     @Column(nullable = false)
//     private Boolean emailVerified = false;
// 
//     @Column(nullable = false, updatable = false)
//     private LocalDateTime createdAt;
// 
//     @Column(nullable = false)
//     private LocalDateTime updatedAt;
// End commented by agent

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "mobile_verified", nullable = false)
    private Boolean mobileVerified = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "identity_status", nullable = false, length = 20)
    private IdentityStatus identityStatus = IdentityStatus.ACTIVE;

    @Column(name = "preferred_language", nullable = false, length = 5, columnDefinition = "varchar(5) default 'en'")
    private String preferredLanguage = "en";

    @Column(name = "language_preference_explicit", nullable = false, columnDefinition = "boolean default false")
    private Boolean languagePreferenceExplicit = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public User() {
    }

    @PrePersist
    protected void onCreate() {
// Commented by agent, reason: Switched timestamps to UTC Instant and defaulted identityStatus
//         LocalDateTime now = LocalDateTime.now();
//         createdAt = now;
//         updatedAt = now;
// End commented by agent
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (mobileVerified == null) {
            mobileVerified = false;
        }
        if (identityStatus == null) {
            identityStatus = IdentityStatus.ACTIVE;
        }
        if (preferredLanguage == null || preferredLanguage.isBlank()) {
            preferredLanguage = "en";
        }
        if (languagePreferenceExplicit == null) {
            languagePreferenceExplicit = false;
        }
    }

    @PreUpdate
    protected void onUpdate() {
// Commented by agent, reason: Switched updatedAt to UTC Instant
//         updatedAt = LocalDateTime.now();
// End commented by agent
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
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

// Commented by agent, reason: Moved email, role, location, active, and emailVerified to RoleAccount and profile entities
//     public String getEmail() {
//         return email;
//     }
// 
//     public void setEmail(String email) {
//         this.email = email;
//     }
// 
//     public String getPasswordHash() {
//         return passwordHash;
//     }
// 
//     public void setPasswordHash(String passwordHash) {
//         this.passwordHash = passwordHash;
//     }
// 
//     public UserRole getRole() {
//         return role;
//     }
// 
//     public void setRole(UserRole role) {
//         this.role = role;
//     }
// 
//     public String getLocation() {
//         return location;
//     }
// 
//     public void setLocation(String location) {
//         this.location = location;
//     }
// 
//     public Boolean getActive() {
//         return active;
//     }
// 
//     public void setActive(Boolean active) {
//         this.active = active;
//     }
// 
//     public Boolean getMobileVerified() {
//         return mobileVerified;
//     }
// 
//     public void setMobileVerified(Boolean mobileVerified) {
//         this.mobileVerified = mobileVerified;
//     }
// 
//     public Boolean getEmailVerified() {
//         return emailVerified;
//     }
// 
//     public void setEmailVerified(Boolean emailVerified) {
//         this.emailVerified = emailVerified;
//     }
// 
//     public LocalDateTime getCreatedAt() {
//         return createdAt;
//     }
// 
//     public LocalDateTime getUpdatedAt() {
//         return updatedAt;
//     }
// End commented by agent

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public Boolean getMobileVerified() {
        return mobileVerified;
    }

    public void setMobileVerified(Boolean mobileVerified) {
        this.mobileVerified = mobileVerified;
    }

    public IdentityStatus getIdentityStatus() {
        return identityStatus;
    }

    public void setIdentityStatus(IdentityStatus identityStatus) {
        this.identityStatus = identityStatus;
    }

    public String getPreferredLanguage() {
        return preferredLanguage;
    }

    public void setPreferredLanguage(String preferredLanguage) {
        this.preferredLanguage = preferredLanguage;
    }

    public Boolean getLanguagePreferenceExplicit() {
        return languagePreferenceExplicit;
    }

    public void setLanguagePreferenceExplicit(Boolean languagePreferenceExplicit) {
        this.languagePreferenceExplicit = languagePreferenceExplicit;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}