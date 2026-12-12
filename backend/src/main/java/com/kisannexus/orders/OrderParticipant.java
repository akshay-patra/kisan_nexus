package com.kisannexus.orders;

import com.kisannexus.common.enums.OrderParticipantType;
import com.kisannexus.common.enums.ParticipationStatus;
import com.kisannexus.common.enums.QuantityUnit;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Tracks farmer or FPO fulfilment allocation within a multi-party order.
 */
@Entity
@Table(
    name = "order_participants",
    indexes = {
        @Index(name = "idx_order_participants_order_id", columnList = "order_id"),
        @Index(name = "idx_order_participants_party", columnList = "participant_type, participant_id")
    }
)
public class OrderParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @Enumerated(EnumType.STRING)
    @Column(name = "participant_type", nullable = false, length = 20)
    private OrderParticipantType participantType;

    @Column(name = "participant_id", nullable = false)
    private Long participantId;

    @Column(name = "allocated_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal allocatedQuantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuantityUnit unit;

    @Column(name = "agreed_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal agreedAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "participation_status", nullable = false, length = 20)
    private ParticipationStatus participationStatus = ParticipationStatus.ALLOCATED;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public OrderParticipant() {
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (participationStatus == null) {
            participationStatus = ParticipationStatus.ALLOCATED;
        }
    }

    public Long getId() {
        return id;
    }

    public Order getOrder() {
        return order;
    }

    public void setOrder(Order order) {
        this.order = order;
    }

    public OrderParticipantType getParticipantType() {
        return participantType;
    }

    public void setParticipantType(OrderParticipantType participantType) {
        this.participantType = participantType;
    }

    public Long getParticipantId() {
        return participantId;
    }

    public void setParticipantId(Long participantId) {
        this.participantId = participantId;
    }

    public BigDecimal getAllocatedQuantity() {
        return allocatedQuantity;
    }

    public void setAllocatedQuantity(BigDecimal allocatedQuantity) {
        this.allocatedQuantity = allocatedQuantity;
    }

    public QuantityUnit getUnit() {
        return unit;
    }

    public void setUnit(QuantityUnit unit) {
        this.unit = unit;
    }

    public BigDecimal getAgreedAmount() {
        return agreedAmount;
    }

    public void setAgreedAmount(BigDecimal agreedAmount) {
        this.agreedAmount = agreedAmount;
    }

    public ParticipationStatus getParticipationStatus() {
        return participationStatus;
    }

    public void setParticipationStatus(ParticipationStatus participationStatus) {
        this.participationStatus = participationStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
