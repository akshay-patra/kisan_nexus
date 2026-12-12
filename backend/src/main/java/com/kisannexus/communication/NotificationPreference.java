package com.kisannexus.communication;

import com.kisannexus.users.User;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "notification_preferences")
public class NotificationPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "in_app_enabled", nullable = false)
    private boolean inAppEnabled = true;

    @Column(name = "email_enabled", nullable = false)
    private boolean emailEnabled = true;

    @Column(name = "sms_enabled", nullable = false)
    private boolean smsEnabled = false;

    @Column(name = "push_enabled", nullable = false)
    private boolean pushEnabled = false;

    @Column(name = "buyer_inquiries_enabled", nullable = false)
    private boolean buyerInquiriesEnabled = true;

    @Column(name = "negotiations_enabled", nullable = false)
    private boolean negotiationsEnabled = true;

    @Column(name = "orders_enabled", nullable = false)
    private boolean ordersEnabled = true;

    @Column(name = "delivery_updates_enabled", nullable = false)
    private boolean deliveryUpdatesEnabled = true;

    @Column(name = "payment_updates_enabled", nullable = false)
    private boolean paymentUpdatesEnabled = true;

    @Column(name = "settlement_updates_enabled", nullable = false)
    private boolean settlementUpdatesEnabled = true;

    @Column(name = "supply_verification_enabled", nullable = false)
    private boolean supplyVerificationEnabled = true;

    @Column(name = "support_tickets_enabled", nullable = false)
    private boolean supportTicketsEnabled = true;

    @Column(name = "announcements_enabled", nullable = false)
    private boolean announcementsEnabled = true;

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
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public boolean isInAppEnabled() { return inAppEnabled; }
    public void setInAppEnabled(boolean inAppEnabled) { this.inAppEnabled = inAppEnabled; }
    public boolean isEmailEnabled() { return emailEnabled; }
    public void setEmailEnabled(boolean emailEnabled) { this.emailEnabled = emailEnabled; }
    public boolean isSmsEnabled() { return smsEnabled; }
    public void setSmsEnabled(boolean smsEnabled) { this.smsEnabled = smsEnabled; }
    public boolean isPushEnabled() { return pushEnabled; }
    public void setPushEnabled(boolean pushEnabled) { this.pushEnabled = pushEnabled; }
    public boolean isBuyerInquiriesEnabled() { return buyerInquiriesEnabled; }
    public void setBuyerInquiriesEnabled(boolean buyerInquiriesEnabled) { this.buyerInquiriesEnabled = buyerInquiriesEnabled; }
    public boolean isNegotiationsEnabled() { return negotiationsEnabled; }
    public void setNegotiationsEnabled(boolean negotiationsEnabled) { this.negotiationsEnabled = negotiationsEnabled; }
    public boolean isOrdersEnabled() { return ordersEnabled; }
    public void setOrdersEnabled(boolean ordersEnabled) { this.ordersEnabled = ordersEnabled; }
    public boolean isDeliveryUpdatesEnabled() { return deliveryUpdatesEnabled; }
    public void setDeliveryUpdatesEnabled(boolean deliveryUpdatesEnabled) { this.deliveryUpdatesEnabled = deliveryUpdatesEnabled; }
    public boolean isPaymentUpdatesEnabled() { return paymentUpdatesEnabled; }
    public void setPaymentUpdatesEnabled(boolean paymentUpdatesEnabled) { this.paymentUpdatesEnabled = paymentUpdatesEnabled; }
    public boolean isSettlementUpdatesEnabled() { return settlementUpdatesEnabled; }
    public void setSettlementUpdatesEnabled(boolean settlementUpdatesEnabled) { this.settlementUpdatesEnabled = settlementUpdatesEnabled; }
    public boolean isSupplyVerificationEnabled() { return supplyVerificationEnabled; }
    public void setSupplyVerificationEnabled(boolean supplyVerificationEnabled) { this.supplyVerificationEnabled = supplyVerificationEnabled; }
    public boolean isSupportTicketsEnabled() { return supportTicketsEnabled; }
    public void setSupportTicketsEnabled(boolean supportTicketsEnabled) { this.supportTicketsEnabled = supportTicketsEnabled; }
    public boolean isAnnouncementsEnabled() { return announcementsEnabled; }
    public void setAnnouncementsEnabled(boolean announcementsEnabled) { this.announcementsEnabled = announcementsEnabled; }
    public Instant getUpdatedAt() { return updatedAt; }
}
