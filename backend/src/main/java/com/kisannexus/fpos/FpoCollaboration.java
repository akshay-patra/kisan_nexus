package com.kisannexus.fpos;

import com.kisannexus.users.User;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "fpo_collaborations")
public class FpoCollaboration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "collaboration_reference", nullable = false, unique = true, length = 64)
    private String collaborationReference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requester_fpo_id", nullable = false)
    private Fpo requesterFpo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "partner_fpo_id", nullable = false)
    private Fpo partnerFpo;

    @Column(name = "status", nullable = false, length = 24)
    private String status = "PENDING";

    @Column(name = "share_supply_visibility", nullable = false)
    private boolean shareSupplyVisibility = false;

    @Column(name = "share_procurement_demand", nullable = false)
    private boolean shareProcurementDemand = false;

    @Column(name = "request_note", length = 500)
    private String requestNote;

    @Column(name = "response_note", length = 500)
    private String responseNote;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "initiated_by_user_id", nullable = false)
    private User initiatedByUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "responded_by_user_id")
    private User respondedByUser;

    @Column(name = "responded_at")
    private Instant respondedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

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
    public String getCollaborationReference() { return collaborationReference; }
    public void setCollaborationReference(String collaborationReference) { this.collaborationReference = collaborationReference; }
    public Fpo getRequesterFpo() { return requesterFpo; }
    public void setRequesterFpo(Fpo requesterFpo) { this.requesterFpo = requesterFpo; }
    public Fpo getPartnerFpo() { return partnerFpo; }
    public void setPartnerFpo(Fpo partnerFpo) { this.partnerFpo = partnerFpo; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public boolean isShareSupplyVisibility() { return shareSupplyVisibility; }
    public void setShareSupplyVisibility(boolean shareSupplyVisibility) { this.shareSupplyVisibility = shareSupplyVisibility; }
    public boolean isShareProcurementDemand() { return shareProcurementDemand; }
    public void setShareProcurementDemand(boolean shareProcurementDemand) { this.shareProcurementDemand = shareProcurementDemand; }
    public String getRequestNote() { return requestNote; }
    public void setRequestNote(String requestNote) { this.requestNote = requestNote; }
    public String getResponseNote() { return responseNote; }
    public void setResponseNote(String responseNote) { this.responseNote = responseNote; }
    public User getInitiatedByUser() { return initiatedByUser; }
    public void setInitiatedByUser(User initiatedByUser) { this.initiatedByUser = initiatedByUser; }
    public User getRespondedByUser() { return respondedByUser; }
    public void setRespondedByUser(User respondedByUser) { this.respondedByUser = respondedByUser; }
    public Instant getRespondedAt() { return respondedAt; }
    public void setRespondedAt(Instant respondedAt) { this.respondedAt = respondedAt; }
    public Instant getRevokedAt() { return revokedAt; }
    public void setRevokedAt(Instant revokedAt) { this.revokedAt = revokedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
