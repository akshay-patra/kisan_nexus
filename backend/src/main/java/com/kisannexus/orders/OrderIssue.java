package com.kisannexus.orders;

import com.kisannexus.common.enums.OrderIssueCategory;
import com.kisannexus.common.enums.OrderIssueStatus;
import com.kisannexus.users.User;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
    name = "order_issues",
    indexes = {
        @Index(name = "idx_order_issues_order", columnList = "order_id, created_at")
    }
)
public class OrderIssue {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "reported_by_user_id", nullable = false)
    private User reportedByUser;

    @Column(name = "reported_by_role", nullable = false, length = 20)
    private String reportedByRole;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private OrderIssueCategory category;

    @Column(nullable = false, length = 1500)
    private String description;

    @Column(name = "evidence_storage_key", length = 500)
    private String evidenceStorageKey;

    @Column(name = "evidence_content_type", length = 100)
    private String evidenceContentType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrderIssueStatus status = OrderIssueStatus.SUBMITTED;

    @Column(name = "resolution_remarks", length = 1000)
    private String resolutionRemarks;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resolved_by_user_id")
    private User resolvedByUser;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public OrderIssue() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (status == null) status = OrderIssueStatus.SUBMITTED;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Order getOrder() { return order; }
    public void setOrder(Order order) { this.order = order; }
    public User getReportedByUser() { return reportedByUser; }
    public void setReportedByUser(User reportedByUser) { this.reportedByUser = reportedByUser; }
    public String getReportedByRole() { return reportedByRole; }
    public void setReportedByRole(String reportedByRole) { this.reportedByRole = reportedByRole; }
    public OrderIssueCategory getCategory() { return category; }
    public void setCategory(OrderIssueCategory category) { this.category = category; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getEvidenceStorageKey() { return evidenceStorageKey; }
    public void setEvidenceStorageKey(String evidenceStorageKey) { this.evidenceStorageKey = evidenceStorageKey; }
    public String getEvidenceContentType() { return evidenceContentType; }
    public void setEvidenceContentType(String evidenceContentType) { this.evidenceContentType = evidenceContentType; }
    public OrderIssueStatus getStatus() { return status; }
    public void setStatus(OrderIssueStatus status) { this.status = status; }
    public String getResolutionRemarks() { return resolutionRemarks; }
    public void setResolutionRemarks(String resolutionRemarks) { this.resolutionRemarks = resolutionRemarks; }
    public User getResolvedByUser() { return resolvedByUser; }
    public void setResolvedByUser(User resolvedByUser) { this.resolvedByUser = resolvedByUser; }
    public Instant getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
