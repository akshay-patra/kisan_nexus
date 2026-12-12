package com.kisannexus.supply;

import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.FarmerCrop;
import com.kisannexus.farmers.FarmerFarm;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
    name = "capture_sessions",
    indexes = {
        @Index(name = "idx_capture_sessions_farmer", columnList = "farmer_id, created_at"),
        @Index(name = "idx_capture_sessions_token", columnList = "session_token")
    }
)
public class CaptureSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_token", nullable = false, unique = true, length = 64)
    private String sessionToken;

    @Column(name = "challenge_nonce", nullable = false, length = 128)
    private String challengeNonce;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "farmer_id", nullable = false)
    private Farmer farmer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supply_listing_id")
    private SupplyListing supplyListing;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "farm_id")
    private FarmerFarm farm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "crop_id")
    private FarmerCrop crop;

    @Column(name = "status", nullable = false, length = 30)
    private String status = "OPEN";

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public CaptureSession() {
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
        if (status == null || status.isBlank()) status = "OPEN";
    }

    public Long getId() { return id; }
    public String getSessionToken() { return sessionToken; }
    public void setSessionToken(String sessionToken) { this.sessionToken = sessionToken; }
    public String getChallengeNonce() { return challengeNonce; }
    public void setChallengeNonce(String challengeNonce) { this.challengeNonce = challengeNonce; }
    public Farmer getFarmer() { return farmer; }
    public void setFarmer(Farmer farmer) { this.farmer = farmer; }
    public SupplyListing getSupplyListing() { return supplyListing; }
    public void setSupplyListing(SupplyListing supplyListing) { this.supplyListing = supplyListing; }
    public FarmerFarm getFarm() { return farm; }
    public void setFarm(FarmerFarm farm) { this.farm = farm; }
    public FarmerCrop getCrop() { return crop; }
    public void setCrop(FarmerCrop crop) { this.crop = crop; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
    public Instant getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
