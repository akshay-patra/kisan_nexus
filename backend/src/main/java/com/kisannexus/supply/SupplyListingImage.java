package com.kisannexus.supply;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * Object-storage reference for a supply listing image.
 */
@Entity
@Table(
    name = "supply_listing_images",
    indexes = {
        @Index(name = "idx_supply_images_listing_sort", columnList = "listing_id, sort_order")
    }
)
public class SupplyListingImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "listing_id", nullable = false)
    private SupplyListing listing;

    @Column(name = "storage_key", nullable = false, length = 500)
    private String storageKey;

    @Column(name = "image_url", length = 1000)
    private String imageUrl;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "capture_session_id")
    private CaptureSession captureSession;

    @Column(name = "evidence_source", nullable = false, length = 30)
    private String evidenceSource = "FILE_UPLOAD";

    @Column(name = "sha256_hash", length = 64)
    private String sha256Hash;

    @Column(name = "content_type", length = 100)
    private String contentType;

    @Column(name = "file_size_bytes")
    private Long fileSizeBytes;

    @Column(name = "original_file_name", length = 255)
    private String originalFileName;

    @Column(name = "captured_at")
    private Instant capturedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public SupplyListingImage() {
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (sortOrder == null) {
            sortOrder = 0;
        }
        if (evidenceSource == null || evidenceSource.isBlank()) {
            evidenceSource = "FILE_UPLOAD";
        }
    }

    public Long getId() {
        return id;
    }

    public SupplyListing getListing() {
        return listing;
    }

    public void setListing(SupplyListing listing) {
        this.listing = listing;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public void setStorageKey(String storageKey) {
        this.storageKey = storageKey;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public CaptureSession getCaptureSession() { return captureSession; }
    public void setCaptureSession(CaptureSession captureSession) { this.captureSession = captureSession; }
    public String getEvidenceSource() { return evidenceSource; }
    public void setEvidenceSource(String evidenceSource) { this.evidenceSource = evidenceSource; }
    public String getSha256Hash() { return sha256Hash; }
    public void setSha256Hash(String sha256Hash) { this.sha256Hash = sha256Hash; }
    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }
    public Long getFileSizeBytes() { return fileSizeBytes; }
    public void setFileSizeBytes(Long fileSizeBytes) { this.fileSizeBytes = fileSizeBytes; }
    public String getOriginalFileName() { return originalFileName; }
    public void setOriginalFileName(String originalFileName) { this.originalFileName = originalFileName; }
    public Instant getCapturedAt() { return capturedAt; }
    public void setCapturedAt(Instant capturedAt) { this.capturedAt = capturedAt; }
}
