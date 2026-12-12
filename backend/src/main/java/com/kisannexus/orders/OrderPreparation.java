package com.kisannexus.orders;

import com.kisannexus.common.enums.PreparationStatus;
import com.kisannexus.common.enums.QualityGrade;
import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.farmers.Farmer;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
    name = "order_preparations",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_order_prep_order_farmer", columnNames = {"order_id", "farmer_id"})
    }
)
public class OrderPreparation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "farmer_id", nullable = false)
    private Farmer farmer;

    @Column(name = "prepared_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal preparedQuantity = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuantityUnit unit;

    @Enumerated(EnumType.STRING)
    @Column(name = "quality_grade_confirmed", length = 20)
    private QualityGrade qualityGradeConfirmed;

    @Column(name = "packaging_notes", length = 500)
    private String packagingNotes;

    @Enumerated(EnumType.STRING)
    @Column(name = "preparation_status", nullable = false, length = 30)
    private PreparationStatus preparationStatus = PreparationStatus.NOT_STARTED;

    @Column(length = 1000)
    private String remarks;

    @Column(name = "ready_at")
    private Instant readyAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public OrderPreparation() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (preparedQuantity == null) preparedQuantity = BigDecimal.ZERO;
        if (preparationStatus == null) preparationStatus = PreparationStatus.NOT_STARTED;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Order getOrder() { return order; }
    public void setOrder(Order order) { this.order = order; }
    public Farmer getFarmer() { return farmer; }
    public void setFarmer(Farmer farmer) { this.farmer = farmer; }
    public BigDecimal getPreparedQuantity() { return preparedQuantity; }
    public void setPreparedQuantity(BigDecimal preparedQuantity) { this.preparedQuantity = preparedQuantity; }
    public QuantityUnit getUnit() { return unit; }
    public void setUnit(QuantityUnit unit) { this.unit = unit; }
    public QualityGrade getQualityGradeConfirmed() { return qualityGradeConfirmed; }
    public void setQualityGradeConfirmed(QualityGrade qualityGradeConfirmed) { this.qualityGradeConfirmed = qualityGradeConfirmed; }
    public String getPackagingNotes() { return packagingNotes; }
    public void setPackagingNotes(String packagingNotes) { this.packagingNotes = packagingNotes; }
    public PreparationStatus getPreparationStatus() { return preparationStatus; }
    public void setPreparationStatus(PreparationStatus preparationStatus) { this.preparationStatus = preparationStatus; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public Instant getReadyAt() { return readyAt; }
    public void setReadyAt(Instant readyAt) { this.readyAt = readyAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
