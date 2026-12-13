package com.kisannexus.logistics;

import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.orders.OrderItem;
import com.kisannexus.users.User;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
        name = "order_quantity_verifications",
        indexes = @Index(name = "idx_order_qty_verification_item_time", columnList = "order_item_id, verified_at")
)
public class OrderQuantityVerification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "order_item_id", nullable = false)
    private OrderItem orderItem;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "verified_by_user_id", nullable = false)
    private User verifiedByUser;

    @Column(name = "ordered_quantity_snapshot", nullable = false, precision = 14, scale = 3)
    private BigDecimal orderedQuantitySnapshot;

    @Column(name = "received_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal receivedQuantity;

    @Column(name = "dispatched_quantity", precision = 14, scale = 3)
    private BigDecimal dispatchedQuantity;

    @Column(name = "accepted_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal acceptedQuantity;

    @Column(name = "rejected_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal rejectedQuantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuantityUnit unit;

    @Column(length = 1000)
    private String notes;

    @Column(name = "evidence_storage_key", length = 500)
    private String evidenceStorageKey;

    @Column(name = "evidence_content_type", length = 100)
    private String evidenceContentType;

    @Column(name = "verified_at", nullable = false, updatable = false)
    private Instant verifiedAt;

    public OrderQuantityVerification() {
    }

    @PrePersist
    protected void onCreate() {
        if (verifiedAt == null) verifiedAt = Instant.now();
    }

    public Long getId() { return id; }
    public OrderItem getOrderItem() { return orderItem; }
    public void setOrderItem(OrderItem orderItem) { this.orderItem = orderItem; }
    public User getVerifiedByUser() { return verifiedByUser; }
    public void setVerifiedByUser(User verifiedByUser) { this.verifiedByUser = verifiedByUser; }
    public BigDecimal getOrderedQuantitySnapshot() { return orderedQuantitySnapshot; }
    public void setOrderedQuantitySnapshot(BigDecimal orderedQuantitySnapshot) { this.orderedQuantitySnapshot = orderedQuantitySnapshot; }
    public BigDecimal getReceivedQuantity() { return receivedQuantity; }
    public void setReceivedQuantity(BigDecimal receivedQuantity) { this.receivedQuantity = receivedQuantity; }
    public BigDecimal getDispatchedQuantity() { return dispatchedQuantity; }
    public void setDispatchedQuantity(BigDecimal dispatchedQuantity) { this.dispatchedQuantity = dispatchedQuantity; }
    public BigDecimal getAcceptedQuantity() { return acceptedQuantity; }
    public void setAcceptedQuantity(BigDecimal acceptedQuantity) { this.acceptedQuantity = acceptedQuantity; }
    public BigDecimal getRejectedQuantity() { return rejectedQuantity; }
    public void setRejectedQuantity(BigDecimal rejectedQuantity) { this.rejectedQuantity = rejectedQuantity; }
    public QuantityUnit getUnit() { return unit; }
    public void setUnit(QuantityUnit unit) { this.unit = unit; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getEvidenceStorageKey() { return evidenceStorageKey; }
    public void setEvidenceStorageKey(String evidenceStorageKey) { this.evidenceStorageKey = evidenceStorageKey; }
    public String getEvidenceContentType() { return evidenceContentType; }
    public void setEvidenceContentType(String evidenceContentType) { this.evidenceContentType = evidenceContentType; }
    public Instant getVerifiedAt() { return verifiedAt; }
}
