package com.kisannexus.supply;

import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.FarmerFarm;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
    name = "location_evidence",
    indexes = {
        @Index(name = "idx_location_evidence_listing", columnList = "supply_listing_id, server_received_at")
    }
)
public class LocationEvidence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "capture_session_id")
    private CaptureSession captureSession;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "supply_listing_id", nullable = false)
    private SupplyListing supplyListing;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "farmer_id", nullable = false)
    private Farmer farmer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "farm_id")
    private FarmerFarm farm;

    @Column(name = "plot_reference", length = 100)
    private String plotReference;

    @Column(name = "latitude", precision = 10, scale = 7)
    private BigDecimal latitude;

    @Column(name = "longitude", precision = 10, scale = 7)
    private BigDecimal longitude;

    @Column(name = "accuracy_meters")
    private Integer accuracyMeters;

    @Column(name = "evidence_source", nullable = false, length = 30)
    private String evidenceSource;

    @Column(name = "device_captured_at")
    private Instant deviceCapturedAt;

    @Column(name = "server_received_at", nullable = false, updatable = false)
    private Instant serverReceivedAt;

    public LocationEvidence() {
    }

    @PrePersist
    protected void onCreate() {
        if (serverReceivedAt == null) serverReceivedAt = Instant.now();
    }

    public Long getId() { return id; }
    public CaptureSession getCaptureSession() { return captureSession; }
    public void setCaptureSession(CaptureSession captureSession) { this.captureSession = captureSession; }
    public SupplyListing getSupplyListing() { return supplyListing; }
    public void setSupplyListing(SupplyListing supplyListing) { this.supplyListing = supplyListing; }
    public Farmer getFarmer() { return farmer; }
    public void setFarmer(Farmer farmer) { this.farmer = farmer; }
    public FarmerFarm getFarm() { return farm; }
    public void setFarm(FarmerFarm farm) { this.farm = farm; }
    public String getPlotReference() { return plotReference; }
    public void setPlotReference(String plotReference) { this.plotReference = plotReference; }
    public BigDecimal getLatitude() { return latitude; }
    public void setLatitude(BigDecimal latitude) { this.latitude = latitude; }
    public BigDecimal getLongitude() { return longitude; }
    public void setLongitude(BigDecimal longitude) { this.longitude = longitude; }
    public Integer getAccuracyMeters() { return accuracyMeters; }
    public void setAccuracyMeters(Integer accuracyMeters) { this.accuracyMeters = accuracyMeters; }
    public String getEvidenceSource() { return evidenceSource; }
    public void setEvidenceSource(String evidenceSource) { this.evidenceSource = evidenceSource; }
    public Instant getDeviceCapturedAt() { return deviceCapturedAt; }
    public void setDeviceCapturedAt(Instant deviceCapturedAt) { this.deviceCapturedAt = deviceCapturedAt; }
    public Instant getServerReceivedAt() { return serverReceivedAt; }
}
