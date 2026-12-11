package com.kisannexus.aggregation;

import com.kisannexus.common.enums.AggregationStatus;
import com.kisannexus.common.enums.QualityGrade;
import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.fpos.Fpo;
import com.kisannexus.products.Product;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
    name = "aggregations",
    indexes = {
        @Index(name = "idx_aggregations_fpo_status", columnList = "fpo_id, aggregation_status"),
        @Index(name = "idx_aggregations_product_status", columnList = "product_id, aggregation_status")
    }
)
public class Aggregation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "fpo_id", nullable = false)
    private Fpo fpo;

    @ManyToOne(optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

// Commented by agent, reason: Replaced Double totalQuantity with BigDecimal targetQuantity and committedQuantity; added aggregationStatus, destination, deliveryWindow, version, and timestamps
//     @Column(nullable = false)
//     private Double totalQuantity;
// 
//     @Enumerated(EnumType.STRING)
//     @Column(nullable = false, length = 20)
//     private QuantityUnit unit;
// 
//     @Enumerated(EnumType.STRING)
//     @Column(length = 20)
//     private QualityGrade qualityGrade;
// 
//     @Column(nullable = false, length = 500)
//     private String location;
// 
//     @Column(nullable = false)
//     private LocalDate aggregationDate;
// End commented by agent

    @Column(name = "target_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal targetQuantity;

    @Column(name = "committed_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal committedQuantity = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuantityUnit unit;

    @Enumerated(EnumType.STRING)
    @Column(name = "quality_grade", length = 20)
    private QualityGrade qualityGrade;

    @Column(nullable = false, length = 500)
    private String location;

    @Column(length = 500)
    private String destination;

    @Column(name = "aggregation_date", nullable = false)
    private LocalDate aggregationDate;

    @Column(name = "delivery_window", length = 100)
    private String deliveryWindow;

    @Enumerated(EnumType.STRING)
    @Column(name = "aggregation_status", nullable = false, length = 30)
    private AggregationStatus aggregationStatus = AggregationStatus.OPEN;

    @Version
    @Column(nullable = false)
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Aggregation() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (committedQuantity == null) {
            committedQuantity = BigDecimal.ZERO;
        }
        if (aggregationStatus == null) {
            aggregationStatus = AggregationStatus.OPEN;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Fpo getFpo() {
        return fpo;
    }

    public void setFpo(Fpo fpo) {
        this.fpo = fpo;
    }

    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
    }

// Commented by agent, reason: Replaced Double totalQuantity getters/setters with targetQuantity, committedQuantity, status, destination, and deliveryWindow
//     public Double getTotalQuantity() {
//         return totalQuantity;
//     }
// 
//     public void setTotalQuantity(Double totalQuantity) {
//         this.totalQuantity = totalQuantity;
//     }
// End commented by agent

    public BigDecimal getTargetQuantity() {
        return targetQuantity;
    }

    public void setTargetQuantity(BigDecimal targetQuantity) {
        this.targetQuantity = targetQuantity;
    }

    public BigDecimal getCommittedQuantity() {
        return committedQuantity;
    }

    public void setCommittedQuantity(BigDecimal committedQuantity) {
        this.committedQuantity = committedQuantity;
    }

    public QuantityUnit getUnit() {
        return unit;
    }

    public void setUnit(QuantityUnit unit) {
        this.unit = unit;
    }

    public QualityGrade getQualityGrade() {
        return qualityGrade;
    }

    public void setQualityGrade(QualityGrade qualityGrade) {
        this.qualityGrade = qualityGrade;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getDestination() {
        return destination;
    }

    public void setDestination(String destination) {
        this.destination = destination;
    }

    public LocalDate getAggregationDate() {
        return aggregationDate;
    }

    public void setAggregationDate(LocalDate aggregationDate) {
        this.aggregationDate = aggregationDate;
    }

    public String getDeliveryWindow() {
        return deliveryWindow;
    }

    public void setDeliveryWindow(String deliveryWindow) {
        this.deliveryWindow = deliveryWindow;
    }

    public AggregationStatus getAggregationStatus() {
        return aggregationStatus;
    }

    public void setAggregationStatus(AggregationStatus aggregationStatus) {
        this.aggregationStatus = aggregationStatus;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}