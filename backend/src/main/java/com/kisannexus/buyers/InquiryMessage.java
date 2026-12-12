package com.kisannexus.buyers;

import com.kisannexus.users.User;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
    name = "inquiry_messages",
    indexes = {
        @Index(name = "idx_inquiry_messages_inquiry", columnList = "inquiry_id, created_at")
    }
)
public class InquiryMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "inquiry_id", nullable = false)
    private BuyerInquiry inquiry;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_user_id", nullable = false)
    private User senderUser;

    @Column(name = "sender_role", nullable = false, length = 20)
    private String senderRole;

    @Column(nullable = false, length = 1200)
    private String body;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public InquiryMessage() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        if (deliveredAt == null) {
            deliveredAt = now;
        }
    }

    public Long getId() { return id; }
    public BuyerInquiry getInquiry() { return inquiry; }
    public void setInquiry(BuyerInquiry inquiry) { this.inquiry = inquiry; }
    public User getSenderUser() { return senderUser; }
    public void setSenderUser(User senderUser) { this.senderUser = senderUser; }
    public String getSenderRole() { return senderRole; }
    public void setSenderRole(String senderRole) { this.senderRole = senderRole; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }
    public Instant getDeliveredAt() { return deliveredAt; }
    public void setDeliveredAt(Instant deliveredAt) { this.deliveredAt = deliveredAt; }
    public Instant getCreatedAt() { return createdAt; }
}
