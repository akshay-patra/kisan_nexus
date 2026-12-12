package com.kisannexus.orders;

import com.kisannexus.common.enums.OfferEventType;
import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.users.User;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
    name = "offer_history",
    indexes = {
        @Index(name = "idx_offer_history_offer_created", columnList = "offer_id, created_at")
    }
)
public class OfferHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "offer_id", nullable = false)
    private BuyerOffer offer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_user_id")
    private User actorUser;

    @Column(name = "actor_role", nullable = false, length = 20)
    private String actorRole;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 30)
    private OfferEventType eventType;

    @Column(name = "proposed_price_per_unit", precision = 12, scale = 2)
    private BigDecimal proposedPricePerUnit;

    @Column(name = "proposed_quantity", precision = 14, scale = 3)
    private BigDecimal proposedQuantity;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private QuantityUnit unit;

    @Column(name = "delivery_terms", length = 500)
    private String deliveryTerms;

    @Column(length = 1200)
    private String message;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public OfferHistory() {
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() { return id; }
    public BuyerOffer getOffer() { return offer; }
    public void setOffer(BuyerOffer offer) { this.offer = offer; }
    public User getActorUser() { return actorUser; }
    public void setActorUser(User actorUser) { this.actorUser = actorUser; }
    public String getActorRole() { return actorRole; }
    public void setActorRole(String actorRole) { this.actorRole = actorRole; }
    public OfferEventType getEventType() { return eventType; }
    public void setEventType(OfferEventType eventType) { this.eventType = eventType; }
    public BigDecimal getProposedPricePerUnit() { return proposedPricePerUnit; }
    public void setProposedPricePerUnit(BigDecimal proposedPricePerUnit) { this.proposedPricePerUnit = proposedPricePerUnit; }
    public BigDecimal getProposedQuantity() { return proposedQuantity; }
    public void setProposedQuantity(BigDecimal proposedQuantity) { this.proposedQuantity = proposedQuantity; }
    public QuantityUnit getUnit() { return unit; }
    public void setUnit(QuantityUnit unit) { this.unit = unit; }
    public String getDeliveryTerms() { return deliveryTerms; }
    public void setDeliveryTerms(String deliveryTerms) { this.deliveryTerms = deliveryTerms; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public Instant getCreatedAt() { return createdAt; }
}
