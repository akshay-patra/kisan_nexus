package com.kisannexus.orders;

import com.kisannexus.buyers.Buyer;
import com.kisannexus.buyers.BuyerRepository;
import com.kisannexus.common.enums.OrderStatus;
import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.requirements.BuyerRequirement;
import com.kisannexus.requirements.RequirementRepository;
import com.kisannexus.supply.SupplyListing;
import com.kisannexus.supply.SupplyReservationService;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Manages order creation with immutable snapshots, stock reservation, and validated status history.
 */
@Service
public class OrderService {

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_TRANSITIONS = Map.of(
            OrderStatus.PENDING, Set.of(OrderStatus.CONFIRMED, OrderStatus.CANCELLED),
            OrderStatus.CONFIRMED, Set.of(OrderStatus.AGGREGATING, OrderStatus.DISPATCHED, OrderStatus.CANCELLED),
            OrderStatus.AGGREGATING, Set.of(OrderStatus.DISPATCHED, OrderStatus.CANCELLED),
            OrderStatus.DISPATCHED, Set.of(OrderStatus.DELIVERED),
            OrderStatus.DELIVERED, Set.of(),
            OrderStatus.CANCELLED, Set.of()
    );

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final BuyerRepository buyerRepository;
    private final RequirementRepository requirementRepository;
    private final UserRepository userRepository;
    private final SupplyReservationService supplyReservationService;

    public OrderService(
            OrderRepository orderRepository,
            OrderStatusHistoryRepository historyRepository,
            BuyerRepository buyerRepository,
            RequirementRepository requirementRepository,
            UserRepository userRepository,
            SupplyReservationService supplyReservationService
    ) {
        this.orderRepository = orderRepository;
        this.historyRepository = historyRepository;
        this.buyerRepository = buyerRepository;
        this.requirementRepository = requirementRepository;
        this.userRepository = userRepository;
        this.supplyReservationService = supplyReservationService;
    }

    public record SupplyLineRequest(
            Long supplyListingId,
            BigDecimal quantity,
            QuantityUnit unit,
            BigDecimal agreedUnitPrice
    ) {
    }

    @Transactional
    public Order placeDirectSupplyOrder(
            Long buyerId,
            Long requirementId,
            String deliveryAddressSnapshot,
            BigDecimal logisticsFee,
            List<SupplyLineRequest> lines,
            Long actorUserId
    ) {
        if (lines == null || lines.isEmpty()) {
            throw new IllegalArgumentException("Order must contain at least one item");
        }
        if (deliveryAddressSnapshot == null || deliveryAddressSnapshot.isBlank()) {
            throw new IllegalArgumentException("Delivery address snapshot is required");
        }

        Buyer buyer = buyerRepository.findById(buyerId)
                .orElseThrow(() -> new IllegalArgumentException("Buyer not found"));
        BuyerRequirement requirement = requirementId == null ? null :
                requirementRepository.findById(requirementId)
                        .orElseThrow(() -> new IllegalArgumentException("Buyer requirement not found"));

        Order order = new Order();
        order.setOrderNumber("ORD-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase());
        order.setBuyer(buyer);
        order.setRequirement(requirement);
        order.setDeliveryAddressSnapshot(deliveryAddressSnapshot.trim());
        order.setCurrency("INR");
        order.setStatus(OrderStatus.PENDING);

        BigDecimal fee = logisticsFee == null ? BigDecimal.ZERO : logisticsFee.setScale(2, RoundingMode.HALF_UP);
        BigDecimal subtotal = BigDecimal.ZERO;

        for (SupplyLineRequest line : lines) {
            SupplyListing listing = supplyReservationService.reserveSupply(
                    line.supplyListingId(),
                    line.quantity(),
                    line.unit()
            );

            BigDecimal unitPrice = (line.agreedUnitPrice() != null
                    ? line.agreedUnitPrice()
                    : listing.getExpectedPricePerUnit()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal qty = line.quantity().setScale(3, RoundingMode.HALF_UP);
            BigDecimal lineTotal = unitPrice.multiply(qty).setScale(2, RoundingMode.HALF_UP);

            OrderItem item = new OrderItem();
            item.setOrder(order);
            item.setProduct(listing.getProduct());
            item.setSupplyListing(listing);
            item.setProductNameSnapshot(listing.getProduct().getName());
            item.setQualityGradeSnapshot(listing.getQuality());
            item.setQuantity(qty);
            item.setUnit(line.unit());
            item.setUnitPrice(unitPrice);
            item.setLineTotal(lineTotal);

            order.getItems().add(item);
            subtotal = subtotal.add(lineTotal);
        }

        order.setSubtotal(subtotal.setScale(2, RoundingMode.HALF_UP));
        order.setLogisticsFee(fee);
        order.setTotalAmount(subtotal.add(fee).setScale(2, RoundingMode.HALF_UP));
        order = orderRepository.save(order);

        recordHistory(order, null, OrderStatus.PENDING, actorUserId, "Order placed");
        return order;
    }

    @Transactional
    public Order transitionStatus(Long orderId, OrderStatus nextStatus, Long actorUserId, String note) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));

        OrderStatus current = order.getStatus();
        Set<OrderStatus> allowed = ALLOWED_TRANSITIONS.getOrDefault(current, Set.of());
        if (!allowed.contains(nextStatus)) {
            throw new IllegalStateException("Invalid order status transition from " + current + " to " + nextStatus);
        }

        Instant now = Instant.now();
        order.setStatus(nextStatus);
        if (nextStatus == OrderStatus.CONFIRMED) {
            order.setConfirmedAt(now);
        } else if (nextStatus == OrderStatus.DELIVERED) {
            order.setDeliveredAt(now);
        } else if (nextStatus == OrderStatus.CANCELLED) {
            order.setCancelledAt(now);
        }
        order = orderRepository.save(order);

        recordHistory(order, current, nextStatus, actorUserId, note);
        return order;
    }

    private void recordHistory(Order order, OrderStatus previousStatus, OrderStatus newStatus, Long actorUserId, String note) {
        User actor = actorUserId == null ? null : userRepository.findById(actorUserId).orElse(null);
        OrderStatusHistory history = new OrderStatusHistory();
        history.setOrder(order);
        history.setPreviousStatus(previousStatus);
        history.setNewStatus(newStatus);
        history.setChangedByUser(actor);
        history.setNote(note);
        historyRepository.save(history);
    }
}
