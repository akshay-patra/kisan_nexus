package com.kisannexus.orders;

import com.kisannexus.common.enums.OrderIssueStatus;
import com.kisannexus.users.User;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
    name = "order_issue_events",
    indexes = {
        @Index(name = "idx_order_issue_events_issue", columnList = "issue_id, created_at")
    }
)
public class OrderIssueEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "issue_id", nullable = false)
    private OrderIssue issue;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_user_id")
    private User actorUser;

    @Column(name = "actor_role", nullable = false, length = 20)
    private String actorRole;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrderIssueStatus status;

    @Column(length = 1000)
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public OrderIssueEvent() {
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() { return id; }
    public OrderIssue getIssue() { return issue; }
    public void setIssue(OrderIssue issue) { this.issue = issue; }
    public User getActorUser() { return actorUser; }
    public void setActorUser(User actorUser) { this.actorUser = actorUser; }
    public String getActorRole() { return actorRole; }
    public void setActorRole(String actorRole) { this.actorRole = actorRole; }
    public OrderIssueStatus getStatus() { return status; }
    public void setStatus(OrderIssueStatus status) { this.status = status; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public Instant getCreatedAt() { return createdAt; }
}
