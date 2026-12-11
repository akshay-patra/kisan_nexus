package com.kisannexus.authentication.otp;

import jakarta.persistence.*;

// Commented by agent, reason: Switched OTP timestamps to UTC Instant and added lookup composite index
// import java.time.LocalDateTime;
// 
// @Entity
// @Table(name = "otp_verifications")
// End commented by agent
import java.time.Instant;

@Entity
@Table(
    name = "otp_verifications",
    indexes = {
        @Index(
            name = "idx_otp_dest_purpose_used_created",
            columnList = "destination, purpose, used, created_at"
        )
    }
)
public class OtpVerification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String destination;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OtpPurpose purpose;

    @Column(nullable = false, length = 255)
    private String otpHash;

// Commented by agent, reason: Replaced LocalDateTime fields with UTC Instant for timezone-aware TIMESTAMPTZ
//     @Column(nullable = false)
//     private LocalDateTime expiresAt;
// 
//     @Column(nullable = false)
//     private Integer attempts = 0;
// 
//     @Column(nullable = false)
//     private Boolean used = false;
// 
//     @Column
//     private LocalDateTime verifiedAt;
// 
//     @Column(nullable = false, updatable = false)
//     private LocalDateTime createdAt;
// End commented by agent

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private Integer attempts = 0;

    @Column(nullable = false)
    private Boolean used = false;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public OtpVerification() {
    }

    @PrePersist
    protected void onCreate() {
// Commented by agent, reason: Switched createdAt to Instant
//         createdAt = LocalDateTime.now();
// End commented by agent
        createdAt = Instant.now();

        if (attempts == null) {
            attempts = 0;
        }

        if (used == null) {
            used = false;
        }
    }

    public Long getId() {
        return id;
    }

    public String getDestination() {
        return destination;
    }

    public void setDestination(String destination) {
        this.destination = destination;
    }

    public OtpPurpose getPurpose() {
        return purpose;
    }

    public void setPurpose(OtpPurpose purpose) {
        this.purpose = purpose;
    }

    public String getOtpHash() {
        return otpHash;
    }

    public void setOtpHash(String otpHash) {
        this.otpHash = otpHash;
    }

// Commented by agent, reason: Replaced LocalDateTime getters/setters with Instant
//     public LocalDateTime getExpiresAt() {
//         return expiresAt;
//     }
// 
//     public void setExpiresAt(LocalDateTime expiresAt) {
//         this.expiresAt = expiresAt;
//     }
// 
//     public Integer getAttempts() {
//         return attempts;
//     }
// 
//     public void setAttempts(Integer attempts) {
//         this.attempts = attempts;
//     }
// 
//     public Boolean getUsed() {
//         return used;
//     }
// 
//     public void setUsed(Boolean used) {
//         this.used = used;
//     }
// 
//     public LocalDateTime getVerifiedAt() {
//         return verifiedAt;
//     }
// 
//     public void setVerifiedAt(LocalDateTime verifiedAt) {
//         this.verifiedAt = verifiedAt;
//     }
// 
//     public LocalDateTime getCreatedAt() {
//         return createdAt;
//     }
// End commented by agent

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Integer getAttempts() {
        return attempts;
    }

    public void setAttempts(Integer attempts) {
        this.attempts = attempts;
    }

    public Boolean getUsed() {
        return used;
    }

    public void setUsed(Boolean used) {
        this.used = used;
    }

    public Instant getVerifiedAt() {
        return verifiedAt;
    }

    public void setVerifiedAt(Instant verifiedAt) {
        this.verifiedAt = verifiedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
