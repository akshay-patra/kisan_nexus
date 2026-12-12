package com.kisannexus.communication;

import com.kisannexus.buyers.Buyer;
import com.kisannexus.buyers.BuyerInquiry;
import com.kisannexus.common.enums.ConversationStatus;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.orders.Order;
import com.kisannexus.supply.SupplyListing;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "conversations", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"farmer_id", "buyer_id"})
})
public class Conversation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "conversation_reference", nullable = false, unique = true, length = 64)
    private String conversationReference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "farmer_id", nullable = false)
    private Farmer farmer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "buyer_id", nullable = false)
    private Buyer buyer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supply_listing_id")
    private SupplyListing supplyListing;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id")
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inquiry_id")
    private BuyerInquiry inquiry;

    @Column(name = "subject", length = 200)
    private String subject;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private ConversationStatus status = ConversationStatus.ACTIVE;

    @Column(name = "last_message_preview", length = 300)
    private String lastMessagePreview;

    @Column(name = "last_message_at")
    private Instant lastMessageAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getConversationReference() { return conversationReference; }
    public void setConversationReference(String conversationReference) { this.conversationReference = conversationReference; }
    public Farmer getFarmer() { return farmer; }
    public void setFarmer(Farmer farmer) { this.farmer = farmer; }
    public Buyer getBuyer() { return buyer; }
    public void setBuyer(Buyer buyer) { this.buyer = buyer; }
    public SupplyListing getSupplyListing() { return supplyListing; }
    public void setSupplyListing(SupplyListing supplyListing) { this.supplyListing = supplyListing; }
    public Order getOrder() { return order; }
    public void setOrder(Order order) { this.order = order; }
    public BuyerInquiry getInquiry() { return inquiry; }
    public void setInquiry(BuyerInquiry inquiry) { this.inquiry = inquiry; }
    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }
    public ConversationStatus getStatus() { return status; }
    public void setStatus(ConversationStatus status) { this.status = status; }
    public String getLastMessagePreview() { return lastMessagePreview; }
    public void setLastMessagePreview(String lastMessagePreview) { this.lastMessagePreview = lastMessagePreview; }
    public Instant getLastMessageAt() { return lastMessageAt; }
    public void setLastMessageAt(Instant lastMessageAt) { this.lastMessageAt = lastMessageAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
