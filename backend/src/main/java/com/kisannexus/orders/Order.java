package com.kisannexus.orders;

import com.kisannexus.buyers.Buyer;
import com.kisannexus.common.enums.OrderStatus;
import com.kisannexus.requirements.BuyerRequirement;
import jakarta.persistence.*;

// Commented by agent, reason: Switched Order timestamps to Instant and added BigDecimal financial fields, requirement FK, snapshots, and lifecycle dates
// import java.time.LocalDateTime;
// End commented by agent
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
    name = "orders",
    indexes = {
        @Index(name = "idx_orders_buyer_status_created", columnList = "buyer_id, status, created_at"),
        @Index(name = "idx_orders_status", columnList = "status")
    }
)
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "buyer_id", nullable = false)
    private Buyer buyer;

    @Column(name = "order_number", nullable = false, unique = true, length = 40)
    private String orderNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requirement_id")
    private BuyerRequirement requirement;

// Commented by agent, reason: Replaced Double totalAmount, deliveryLocation, LocalDateTime createdAt, and unidirectional @JoinColumn items with BigDecimal money fields, address snapshot, lifecycle timestamps, and mappedBy="order"
//     @Column(nullable = false)
//     private Double totalAmount;
// 
//     @Enumerated(EnumType.STRING)
//     @Column(nullable = false, length = 30)
//     private OrderStatus status = OrderStatus.PENDING;
// 
//     @Column(length = 500)
//     private String deliveryLocation;
// 
//     @Column(nullable = false)
//     private LocalDateTime createdAt;
// 
//     @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
//     @JoinColumn(name = "order_id")
//     private List<OrderItem> items = new ArrayList<>();
// End commented by agent

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(name = "logistics_fee", nullable = false, precision = 12, scale = 2)
    private BigDecimal logisticsFee = BigDecimal.ZERO;

    @Column(name = "total_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrderStatus status = OrderStatus.PENDING;

    @Column(name = "delivery_address_snapshot", nullable = false, length = 500)
    private String deliveryAddressSnapshot;

    @Column(name = "placed_at", nullable = false)
    private Instant placedAt;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    public Order() {
    }

    @PrePersist
    protected void onCreate() {
// Commented by agent, reason: Switched createdAt to Instant and added defaults for placedAt, updatedAt, currency, and fees
//         createdAt = LocalDateTime.now();
// End commented by agent
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (placedAt == null) {
            placedAt = now;
        }
        if (currency == null) {
            currency = "INR";
        }
        if (subtotal == null) {
            subtotal = BigDecimal.ZERO;
        }
        if (logisticsFee == null) {
            logisticsFee = BigDecimal.ZERO;
        }
        if (totalAmount == null) {
            totalAmount = BigDecimal.ZERO;
        }
        if (status == null) {
            status = OrderStatus.PENDING;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Buyer getBuyer() {
        return buyer;
    }

    public void setBuyer(Buyer buyer) {
        this.buyer = buyer;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public void setOrderNumber(String orderNumber) {
        this.orderNumber = orderNumber;
    }

    public BuyerRequirement getRequirement() {
        return requirement;
    }

    public void setRequirement(BuyerRequirement requirement) {
        this.requirement = requirement;
    }

// Commented by agent, reason: Replaced Double totalAmount, deliveryLocation, and LocalDateTime createdAt getters/setters with BigDecimal money fields and Instant lifecycle timestamps
//     public Double getTotalAmount() {
//         return totalAmount;
//     }
// 
//     public void setTotalAmount(Double totalAmount) {
//         this.totalAmount = totalAmount;
//     }
// 
//     public OrderStatus getStatus() {
//         return status;
//     }
// 
//     public void setStatus(OrderStatus status) {
//         this.status = status;
//     }
// 
//     public String getDeliveryLocation() {
//         return deliveryLocation;
//     }
// 
//     public void setDeliveryLocation(String deliveryLocation) {
//         this.deliveryLocation = deliveryLocation;
//     }
// 
//     public LocalDateTime getCreatedAt() {
//         return createdAt;
//     }
// End commented by agent

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public void setSubtotal(BigDecimal subtotal) {
        this.subtotal = subtotal;
    }

    public BigDecimal getLogisticsFee() {
        return logisticsFee;
    }

    public void setLogisticsFee(BigDecimal logisticsFee) {
        this.logisticsFee = logisticsFee;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    public String getDeliveryAddressSnapshot() {
        return deliveryAddressSnapshot;
    }

    public void setDeliveryAddressSnapshot(String deliveryAddressSnapshot) {
        this.deliveryAddressSnapshot = deliveryAddressSnapshot;
    }

    public Instant getPlacedAt() {
        return placedAt;
    }

    public void setPlacedAt(Instant placedAt) {
        this.placedAt = placedAt;
    }

    public Instant getConfirmedAt() {
        return confirmedAt;
    }

    public void setConfirmedAt(Instant confirmedAt) {
        this.confirmedAt = confirmedAt;
    }

    public Instant getDeliveredAt() {
        return deliveredAt;
    }

    public void setDeliveredAt(Instant deliveredAt) {
        this.deliveredAt = deliveredAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public void setCancelledAt(Instant cancelledAt) {
        this.cancelledAt = cancelledAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public List<OrderItem> getItems() {
        return items;
    }

    public void setItems(List<OrderItem> items) {
        this.items = items;
    }
}