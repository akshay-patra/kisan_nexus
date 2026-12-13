package com.kisannexus.logistics;

import com.kisannexus.common.enums.OrderQualityInspectionResult;
import com.kisannexus.common.enums.QualityGrade;
import com.kisannexus.orders.OrderItem;
import com.kisannexus.users.User;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
        name = "order_quality_inspections",
        indexes = @Index(name = "idx_order_quality_inspection_item_time", columnList = "order_item_id, inspected_at")
)
public class OrderQualityInspection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "order_item_id", nullable = false)
    private OrderItem orderItem;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "inspected_by_user_id", nullable = false)
    private User inspectedByUser;

    @Column(name = "inspector_role", nullable = false, length = 24)
    private String inspectorRole;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private OrderQualityInspectionResult result;

    @Enumerated(EnumType.STRING)
    @Column(name = "expected_grade", length = 20)
    private QualityGrade expectedGrade;

    @Enumerated(EnumType.STRING)
    @Column(name = "observed_grade", length = 20)
    private QualityGrade observedGrade;

    @Column(name = "visual_condition", length = 160)
    private String visualCondition;

    @Column(name = "moisture_percent", precision = 5, scale = 2)
    private BigDecimal moisturePercent;

    @Column(name = "packaging_condition", length = 160)
    private String packagingCondition;

    @Column(length = 1000)
    private String notes;

    @Column(name = "evidence_storage_key", length = 500)
    private String evidenceStorageKey;

    @Column(name = "evidence_content_type", length = 100)
    private String evidenceContentType;

    @Column(name = "inspected_at", nullable = false, updatable = false)
    private Instant inspectedAt;

    public OrderQualityInspection() {
    }

    @PrePersist
    protected void onCreate() {
        if (inspectedAt == null) inspectedAt = Instant.now();
    }

    public Long getId() { return id; }
    public OrderItem getOrderItem() { return orderItem; }
    public void setOrderItem(OrderItem orderItem) { this.orderItem = orderItem; }
    public User getInspectedByUser() { return inspectedByUser; }
    public void setInspectedByUser(User inspectedByUser) { this.inspectedByUser = inspectedByUser; }
    public String getInspectorRole() { return inspectorRole; }
    public void setInspectorRole(String inspectorRole) { this.inspectorRole = inspectorRole; }
    public OrderQualityInspectionResult getResult() { return result; }
    public void setResult(OrderQualityInspectionResult result) { this.result = result; }
    public QualityGrade getExpectedGrade() { return expectedGrade; }
    public void setExpectedGrade(QualityGrade expectedGrade) { this.expectedGrade = expectedGrade; }
    public QualityGrade getObservedGrade() { return observedGrade; }
    public void setObservedGrade(QualityGrade observedGrade) { this.observedGrade = observedGrade; }
    public String getVisualCondition() { return visualCondition; }
    public void setVisualCondition(String visualCondition) { this.visualCondition = visualCondition; }
    public BigDecimal getMoisturePercent() { return moisturePercent; }
    public void setMoisturePercent(BigDecimal moisturePercent) { this.moisturePercent = moisturePercent; }
    public String getPackagingCondition() { return packagingCondition; }
    public void setPackagingCondition(String packagingCondition) { this.packagingCondition = packagingCondition; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getEvidenceStorageKey() { return evidenceStorageKey; }
    public void setEvidenceStorageKey(String evidenceStorageKey) { this.evidenceStorageKey = evidenceStorageKey; }
    public String getEvidenceContentType() { return evidenceContentType; }
    public void setEvidenceContentType(String evidenceContentType) { this.evidenceContentType = evidenceContentType; }
    public Instant getInspectedAt() { return inspectedAt; }
}
