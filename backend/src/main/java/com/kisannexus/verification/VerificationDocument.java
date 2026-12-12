package com.kisannexus.verification;

import com.kisannexus.buyers.Buyer;
import com.kisannexus.common.enums.VerificationDocumentType;
import com.kisannexus.common.enums.VerificationOwnerType;
import com.kisannexus.common.enums.VerificationStatus;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.fpos.Fpo;
import com.kisannexus.users.RoleAccount;
import com.kisannexus.users.User;

import jakarta.persistence.*;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Stores verification document references with explicit FKs per profile/organization type.
 */
@Entity
@Table(
    name = "verification_documents",
    indexes = {
        @Index(name = "idx_verif_docs_status", columnList = "review_status"),
        @Index(name = "idx_verif_docs_farmer", columnList = "farmer_id"),
        @Index(name = "idx_verif_docs_buyer", columnList = "buyer_id"),
        @Index(name = "idx_verif_docs_fpo", columnList = "fpo_id")
    }
)
public class VerificationDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "owner_type", nullable = false, length = 20)
    private VerificationOwnerType ownerType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "farmer_id")
    private Farmer farmer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "buyer_id")
    private Buyer buyer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fpo_id")
    private Fpo fpo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "role_account_id")
    private RoleAccount roleAccount;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 40)
    private VerificationDocumentType documentType;

    @Column(name = "storage_key", nullable = false, length = 500)
    private String storageKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false, length = 20)
    private VerificationStatus reviewStatus = VerificationStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by_user_id")
    private User reviewedByUser;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "uploaded_at", nullable = false, updatable = false)
    private Instant uploadedAt;

    @Column(name = "document_name", length = 180)
    private String documentName;

    @Column(name = "document_category", length = 40)
    private String documentCategory;

    @Column(name = "original_file_name", length = 255)
    private String originalFileName;

    @Column(name = "content_type", length = 100)
    private String contentType;

    @Column(name = "file_size_bytes")
    private Long fileSizeBytes;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @Column(name = "farm_id")
    private Long farmId;

    @Column(name = "replaced_by_id")
    private Long replacedById;

    @Column(name = "updated_at")
    private Instant updatedAt;

    public VerificationDocument() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (uploadedAt == null) {
            uploadedAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
        if (reviewStatus == null) {
            reviewStatus = VerificationStatus.PENDING;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public VerificationOwnerType getOwnerType() {
        return ownerType;
    }

    public void setOwnerType(VerificationOwnerType ownerType) {
        this.ownerType = ownerType;
    }

    public Farmer getFarmer() {
        return farmer;
    }

    public void setFarmer(Farmer farmer) {
        this.farmer = farmer;
    }

    public Buyer getBuyer() {
        return buyer;
    }

    public void setBuyer(Buyer buyer) {
        this.buyer = buyer;
    }

    public Fpo getFpo() {
        return fpo;
    }

    public void setFpo(Fpo fpo) {
        this.fpo = fpo;
    }

    public RoleAccount getRoleAccount() {
        return roleAccount;
    }

    public void setRoleAccount(RoleAccount roleAccount) {
        this.roleAccount = roleAccount;
    }

    public VerificationDocumentType getDocumentType() {
        return documentType;
    }

    public void setDocumentType(VerificationDocumentType documentType) {
        this.documentType = documentType;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public void setStorageKey(String storageKey) {
        this.storageKey = storageKey;
    }

    public VerificationStatus getReviewStatus() {
        return reviewStatus;
    }

    public void setReviewStatus(VerificationStatus reviewStatus) {
        this.reviewStatus = reviewStatus;
    }

    public User getReviewedByUser() {
        return reviewedByUser;
    }

    public void setReviewedByUser(User reviewedByUser) {
        this.reviewedByUser = reviewedByUser;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }

    public void setReviewedAt(Instant reviewedAt) {
        this.reviewedAt = reviewedAt;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }

    public Instant getUploadedAt() {
        return uploadedAt;
    }

    public String getDocumentName() {
        return documentName;
    }

    public void setDocumentName(String documentName) {
        this.documentName = documentName;
    }

    public String getDocumentCategory() {
        return documentCategory;
    }

    public void setDocumentCategory(String documentCategory) {
        this.documentCategory = documentCategory;
    }

    public String getOriginalFileName() {
        return originalFileName;
    }

    public void setOriginalFileName(String originalFileName) {
        this.originalFileName = originalFileName;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public Long getFileSizeBytes() {
        return fileSizeBytes;
    }

    public void setFileSizeBytes(Long fileSizeBytes) {
        this.fileSizeBytes = fileSizeBytes;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public void setExpiryDate(LocalDate expiryDate) {
        this.expiryDate = expiryDate;
    }

    public Long getFarmId() {
        return farmId;
    }

    public void setFarmId(Long farmId) {
        this.farmId = farmId;
    }

    public Long getReplacedById() {
        return replacedById;
    }

    public void setReplacedById(Long replacedById) {
        this.replacedById = replacedById;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
