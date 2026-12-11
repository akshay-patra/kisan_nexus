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
}
