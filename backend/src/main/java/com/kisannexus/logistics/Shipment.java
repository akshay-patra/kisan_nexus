package com.kisannexus.logistics;

import com.kisannexus.common.enums.ShipmentStatus;
import com.kisannexus.common.enums.PickupStatus;
import com.kisannexus.orders.Order;
import com.kisannexus.users.User;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Planned and executed shipment record for an order.
 */
@Entity
@Table(
    name = "shipments",
    indexes = {
        @Index(name = "idx_shipments_order_status", columnList = "order_id, shipment_status")
    }
)
public class Shipment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @Column(name = "carrier_name", length = 150)
    private String carrierName;

    @Column(name = "vehicle_type", length = 80)
    private String vehicleType;

    @Column(name = "vehicle_number", length = 50)
    private String vehicleNumber;

    @Column(nullable = false, length = 500)
    private String origin;

    @Column(nullable = false, length = 500)
    private String destination;

    @Column(name = "planned_pickup_at")
    private Instant plannedPickupAt;

    @Column(name = "actual_pickup_at")
    private Instant actualPickupAt;

    @Column(name = "estimated_delivery_at")
    private Instant estimatedDeliveryAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "shipment_status", nullable = false, length = 30)
    private ShipmentStatus shipmentStatus = ShipmentStatus.PLANNED;

    @Enumerated(EnumType.STRING)
    @Column(name = "pickup_status", length = 30)
    private PickupStatus pickupStatus;

    @Column(name = "tracking_reference", unique = true, length = 100)
    private String trackingReference;

    @Column(name = "collection_centre", length = 255)
    private String collectionCentre;

    @Column(name = "pickup_window", length = 120)
    private String pickupWindow;

    @Column(name = "pickup_instructions", length = 500)
    private String pickupInstructions;

    @Column(name = "reschedule_count", nullable = false)
    private Integer rescheduleCount = 0;

    @Column(name = "delivered_quantity", precision = 14, scale = 3)
    private BigDecimal deliveredQuantity;

    @Column(name = "quantity_discrepancy", precision = 14, scale = 3)
    private BigDecimal quantityDiscrepancy;

    @Column(name = "delivery_remarks", length = 1000)
    private String deliveryRemarks;

    @Column(name = "delivery_proof_storage_key", length = 500)
    private String deliveryProofStorageKey;

    @Column(name = "delivery_proof_content_type", length = 100)
    private String deliveryProofContentType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "receiver_confirmed_by_user_id")
    private User receiverConfirmedByUser;

    @Column(name = "receiver_confirmed_at")
    private Instant receiverConfirmedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Shipment() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (shipmentStatus == null) {
            shipmentStatus = ShipmentStatus.PLANNED;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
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

    public String getCarrierName() {
        return carrierName;
    }

    public void setCarrierName(String carrierName) {
        this.carrierName = carrierName;
    }

    public String getVehicleType() {
        return vehicleType;
    }

    public void setVehicleType(String vehicleType) {
        this.vehicleType = vehicleType;
    }

    public String getVehicleNumber() {
        return vehicleNumber;
    }

    public void setVehicleNumber(String vehicleNumber) {
        this.vehicleNumber = vehicleNumber;
    }

    public String getOrigin() {
        return origin;
    }

    public void setOrigin(String origin) {
        this.origin = origin;
    }

    public String getDestination() {
        return destination;
    }

    public void setDestination(String destination) {
        this.destination = destination;
    }

    public Instant getPlannedPickupAt() {
        return plannedPickupAt;
    }

    public void setPlannedPickupAt(Instant plannedPickupAt) {
        this.plannedPickupAt = plannedPickupAt;
    }

    public Instant getActualPickupAt() {
        return actualPickupAt;
    }

    public void setActualPickupAt(Instant actualPickupAt) {
        this.actualPickupAt = actualPickupAt;
    }

    public Instant getEstimatedDeliveryAt() {
        return estimatedDeliveryAt;
    }

    public void setEstimatedDeliveryAt(Instant estimatedDeliveryAt) {
        this.estimatedDeliveryAt = estimatedDeliveryAt;
    }

    public Instant getDeliveredAt() {
        return deliveredAt;
    }

    public void setDeliveredAt(Instant deliveredAt) {
        this.deliveredAt = deliveredAt;
    }

    public ShipmentStatus getShipmentStatus() {
        return shipmentStatus;
    }

    public void setShipmentStatus(ShipmentStatus shipmentStatus) {
        this.shipmentStatus = shipmentStatus;
    }

    public PickupStatus getPickupStatus() {
        return pickupStatus;
    }

    public void setPickupStatus(PickupStatus pickupStatus) {
        this.pickupStatus = pickupStatus;
    }

    public String getTrackingReference() {
        return trackingReference;
    }

    public void setTrackingReference(String trackingReference) {
        this.trackingReference = trackingReference;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public String getCollectionCentre() { return collectionCentre; }
    public void setCollectionCentre(String collectionCentre) { this.collectionCentre = collectionCentre; }
    public String getPickupWindow() { return pickupWindow; }
    public void setPickupWindow(String pickupWindow) { this.pickupWindow = pickupWindow; }
    public String getPickupInstructions() { return pickupInstructions; }
    public void setPickupInstructions(String pickupInstructions) { this.pickupInstructions = pickupInstructions; }
    public Integer getRescheduleCount() { return rescheduleCount; }
    public void setRescheduleCount(Integer rescheduleCount) { this.rescheduleCount = rescheduleCount; }
    public BigDecimal getDeliveredQuantity() { return deliveredQuantity; }
    public void setDeliveredQuantity(BigDecimal deliveredQuantity) { this.deliveredQuantity = deliveredQuantity; }
    public BigDecimal getQuantityDiscrepancy() { return quantityDiscrepancy; }
    public void setQuantityDiscrepancy(BigDecimal quantityDiscrepancy) { this.quantityDiscrepancy = quantityDiscrepancy; }
    public String getDeliveryRemarks() { return deliveryRemarks; }
    public void setDeliveryRemarks(String deliveryRemarks) { this.deliveryRemarks = deliveryRemarks; }
    public String getDeliveryProofStorageKey() { return deliveryProofStorageKey; }
    public void setDeliveryProofStorageKey(String deliveryProofStorageKey) { this.deliveryProofStorageKey = deliveryProofStorageKey; }
    public String getDeliveryProofContentType() { return deliveryProofContentType; }
    public void setDeliveryProofContentType(String deliveryProofContentType) { this.deliveryProofContentType = deliveryProofContentType; }
    public User getReceiverConfirmedByUser() { return receiverConfirmedByUser; }
    public void setReceiverConfirmedByUser(User receiverConfirmedByUser) { this.receiverConfirmedByUser = receiverConfirmedByUser; }
    public Instant getReceiverConfirmedAt() { return receiverConfirmedAt; }
    public void setReceiverConfirmedAt(Instant receiverConfirmedAt) { this.receiverConfirmedAt = receiverConfirmedAt; }
}
