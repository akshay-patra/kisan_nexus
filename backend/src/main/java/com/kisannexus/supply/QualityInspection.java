package com.kisannexus.supply;

import com.kisannexus.common.enums.InspectionStatus;
import com.kisannexus.common.enums.QualityGrade;
import com.kisannexus.users.User;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
    name = "quality_inspections",
    indexes = {
        @Index(name = "idx_quality_inspections_listing", columnList = "supply_listing_id, created_at")
    }
)
public class QualityInspection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "supply_listing_id", nullable = false)
    private SupplyListing supplyListing;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inspector_user_id")
    private User inspectorUser;

    @Enumerated(EnumType.STRING)
    @Column(name = "inspection_status", nullable = false, length = 30)
    private InspectionStatus inspectionStatus = InspectionStatus.NOT_INSPECTED;

    @Enumerated(EnumType.STRING)
    @Column(name = "grade_observed", length = 20)
    private QualityGrade gradeObserved;

    @Column(name = "notes", length = 1000)
    private String notes;

    @Column(name = "inspected_at")
    private Instant inspectedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public QualityInspection() {
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
        if (inspectionStatus == null) inspectionStatus = InspectionStatus.NOT_INSPECTED;
    }

    public Long getId() { return id; }
    public SupplyListing getSupplyListing() { return supplyListing; }
    public void setSupplyListing(SupplyListing supplyListing) { this.supplyListing = supplyListing; }
    public User getInspectorUser() { return inspectorUser; }
    public void setInspectorUser(User inspectorUser) { this.inspectorUser = inspectorUser; }
    public InspectionStatus getInspectionStatus() { return inspectionStatus; }
    public void setInspectionStatus(InspectionStatus inspectionStatus) { this.inspectionStatus = inspectionStatus; }
    public QualityGrade getGradeObserved() { return gradeObserved; }
    public void setGradeObserved(QualityGrade gradeObserved) { this.gradeObserved = gradeObserved; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Instant getInspectedAt() { return inspectedAt; }
    public void setInspectedAt(Instant inspectedAt) { this.inspectedAt = inspectedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
