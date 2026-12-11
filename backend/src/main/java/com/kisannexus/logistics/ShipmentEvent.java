package com.kisannexus.logistics;

import com.kisannexus.common.enums.ShipmentEventType;
import com.kisannexus.users.User;
import jakarta.persistence.*;

import java.time.Instant;

/**
 * Append-only milestone event for a shipment.
 */
@Entity
@Table(
    name = "shipment_events",
    indexes = {
        @Index(name = "idx_shipment_events_shipment_time", columnList = "shipment_id, event_time")
    }
)
public class ShipmentEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "shipment_id", nullable = false)
    private Shipment shipment;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 30)
    private ShipmentEventType eventType;

    @Column(name = "event_time", nullable = false)
    private Instant eventTime;

    @Column(name = "location_text", length = 255)
    private String locationText;

    @Column(length = 500)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id")
    private User createdByUser;

    public ShipmentEvent() {
    }

    @PrePersist
    protected void onCreate() {
        if (eventTime == null) {
            eventTime = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public Shipment getShipment() {
        return shipment;
    }

    public void setShipment(Shipment shipment) {
        this.shipment = shipment;
    }

    public ShipmentEventType getEventType() {
        return eventType;
    }

    public void setEventType(ShipmentEventType eventType) {
        this.eventType = eventType;
    }

    public Instant getEventTime() {
        return eventTime;
    }

    public void setEventTime(Instant eventTime) {
        this.eventTime = eventTime;
    }

    public String getLocationText() {
        return locationText;
    }

    public void setLocationText(String locationText) {
        this.locationText = locationText;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public User getCreatedByUser() {
        return createdByUser;
    }

    public void setCreatedByUser(User createdByUser) {
        this.createdByUser = createdByUser;
    }
}
