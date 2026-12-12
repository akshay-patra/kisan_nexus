package com.kisannexus.users;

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

    @Column(name = "email", length = 255)
    private String email;

    @Column(name = "email_verified", nullable = false)
    private Boolean emailVerified = false;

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

    @Column(name = "token_version", nullable = false)
    private Long tokenVersion = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public User() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (mobileVerified == null) {
            mobileVerified = false;
        }
        if (emailVerified == null) {
            emailVerified = false;
        }
        if (email != null) {
            String trimmed = email.trim().toLowerCase();
            email = trimmed.isEmpty() ? null : trimmed;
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
        if (tokenVersion == null) {
            tokenVersion = 0L;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
        if (email != null) {
            String trimmed = email.trim().toLowerCase();
            email = trimmed.isEmpty() ? null : trimmed;
        }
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

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email == null || email.isBlank() ? null : email.trim().toLowerCase();
    }

    public Boolean getEmailVerified() {
        return emailVerified;
    }

    public void setEmailVerified(Boolean emailVerified) {
        this.emailVerified = emailVerified;
    }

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

    public Long getTokenVersion() {
        return tokenVersion;
    }

    public void setTokenVersion(Long tokenVersion) {
        this.tokenVersion = tokenVersion;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}