package com.kisannexus.buyers;

import com.kisannexus.common.enums.ConnectionStatus;
import com.kisannexus.farmers.Farmer;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
    name = "buyer_connections",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_buyer_connections_farmer_buyer", columnNames = {"farmer_id", "buyer_id"})
    },
    indexes = {
        @Index(name = "idx_buyer_conn_farmer_status", columnList = "farmer_id, status, updated_at"),
        @Index(name = "idx_buyer_conn_buyer_status", columnList = "buyer_id, status, updated_at")
    }
)
public class BuyerConnection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "farmer_id", nullable = false)
    private Farmer farmer;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "buyer_id", nullable = false)
    private Buyer buyer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ConnectionStatus status = ConnectionStatus.PENDING;

    @Column(name = "initiated_by", nullable = false, length = 20)
    private String initiatedBy = "FARMER";

    @Column(name = "request_note", length = 500)
    private String requestNote;

    @Column(name = "response_note", length = 500)
    private String responseNote;

    @Column(name = "requested_at", nullable = false, updatable = false)
    private Instant requestedAt;

    @Column(name = "responded_at")
    private Instant respondedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public BuyerConnection() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        requestedAt = now;
        updatedAt = now;
        if (status == null) status = ConnectionStatus.PENDING;
        if (initiatedBy == null) initiatedBy = "FARMER";
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Farmer getFarmer() { return farmer; }
    public void setFarmer(Farmer farmer) { this.farmer = farmer; }
    public Buyer getBuyer() { return buyer; }
    public void setBuyer(Buyer buyer) { this.buyer = buyer; }
    public ConnectionStatus getStatus() { return status; }
    public void setStatus(ConnectionStatus status) { this.status = status; }
    public String getInitiatedBy() { return initiatedBy; }
    public void setInitiatedBy(String initiatedBy) { this.initiatedBy = initiatedBy; }
    public String getRequestNote() { return requestNote; }
    public void setRequestNote(String requestNote) { this.requestNote = requestNote; }
    public String getResponseNote() { return responseNote; }
    public void setResponseNote(String responseNote) { this.responseNote = responseNote; }
    public Instant getRequestedAt() { return requestedAt; }
    public Instant getRespondedAt() { return respondedAt; }
    public void setRespondedAt(Instant respondedAt) { this.respondedAt = respondedAt; }
    public Instant getClosedAt() { return closedAt; }
    public void setClosedAt(Instant closedAt) { this.closedAt = closedAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
