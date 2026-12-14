package com.kisannexus.orders;

import com.kisannexus.audit.AuditLog;
import com.kisannexus.audit.AuditLogRepository;
import com.kisannexus.common.enums.NotificationChannel;
import com.kisannexus.common.enums.NotificationDeliveryStatus;
import com.kisannexus.common.enums.OrderStatus;
import com.kisannexus.common.enums.UserRole;
import com.kisannexus.notifications.Notification;
import com.kisannexus.notifications.NotificationRepository;
import com.kisannexus.supply.SupplyReservationService;
import com.kisannexus.users.User;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

@Service
public class OrderStateTransitionService {

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_TRANSITIONS = buildTransitions();

    private static final Set<OrderStatus> FARMER_TARGETS = Set.of(
            OrderStatus.CONFIRMED,
            OrderStatus.PREPARING,
            OrderStatus.READY_FOR_PICKUP,
            OrderStatus.PICKUP_SCHEDULED,
            OrderStatus.PICKED_UP,
            OrderStatus.IN_TRANSIT,
            OrderStatus.DELIVERED,
            OrderStatus.CANCELLATION_REQUESTED,
            OrderStatus.CANCELLED,
            OrderStatus.DELIVERY_FAILED,
            OrderStatus.DISPUTED,
            OrderStatus.ON_HOLD
    );

    private static final Set<OrderStatus> BUYER_TARGETS = Set.of(
            OrderStatus.COMPLETED,
            OrderStatus.CANCELLATION_REQUESTED,
            OrderStatus.CANCELLED,
            OrderStatus.DISPUTED
    );

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final NotificationRepository notificationRepository;
    private final AuditLogRepository auditLogRepository;
    private final SupplyReservationService supplyReservationService;
    private final RequirementFulfillmentService requirementFulfillmentService;

    public OrderStateTransitionService(
            OrderRepository orderRepository,
            OrderStatusHistoryRepository historyRepository,
            NotificationRepository notificationRepository,
            AuditLogRepository auditLogRepository,
            SupplyReservationService supplyReservationService,
            RequirementFulfillmentService requirementFulfillmentService
    ) {
        this.orderRepository = orderRepository;
        this.historyRepository = historyRepository;
        this.notificationRepository = notificationRepository;
        this.auditLogRepository = auditLogRepository;
        this.supplyReservationService = supplyReservationService;
        this.requirementFulfillmentService = requirementFulfillmentService;
    }

    private static Map<OrderStatus, Set<OrderStatus>> buildTransitions() {
        Map<OrderStatus, Set<OrderStatus>> map = new EnumMap<>(OrderStatus.class);
        map.put(OrderStatus.PENDING, Set.of(OrderStatus.CONFIRMED, OrderStatus.CANCELLED));
        map.put(OrderStatus.CONFIRMED, Set.of(OrderStatus.PREPARING, OrderStatus.READY_FOR_PICKUP,
                OrderStatus.PICKUP_SCHEDULED, OrderStatus.CANCELLATION_REQUESTED, OrderStatus.CANCELLED,
                OrderStatus.ON_HOLD, OrderStatus.DISPUTED));
        map.put(OrderStatus.AGGREGATING, Set.of(OrderStatus.DISPATCHED, OrderStatus.CANCELLED));
        map.put(OrderStatus.PREPARING, Set.of(OrderStatus.READY_FOR_PICKUP, OrderStatus.PICKUP_SCHEDULED,
                OrderStatus.CANCELLATION_REQUESTED, OrderStatus.ON_HOLD, OrderStatus.DISPUTED));
        map.put(OrderStatus.READY_FOR_PICKUP, Set.of(OrderStatus.PICKUP_SCHEDULED, OrderStatus.PICKED_UP,
                OrderStatus.CANCELLATION_REQUESTED, OrderStatus.ON_HOLD, OrderStatus.DISPUTED));
        map.put(OrderStatus.PICKUP_SCHEDULED, Set.of(OrderStatus.PICKED_UP, OrderStatus.READY_FOR_PICKUP,
                OrderStatus.CANCELLATION_REQUESTED, OrderStatus.CANCELLED, OrderStatus.ON_HOLD, OrderStatus.DISPUTED));
        map.put(OrderStatus.PICKED_UP, Set.of(OrderStatus.IN_TRANSIT, OrderStatus.DELIVERED,
                OrderStatus.DELIVERY_FAILED, OrderStatus.DISPUTED));
        map.put(OrderStatus.DISPATCHED, Set.of(OrderStatus.IN_TRANSIT, OrderStatus.DELIVERED, OrderStatus.DISPUTED));
        map.put(OrderStatus.IN_TRANSIT, Set.of(OrderStatus.DELIVERED, OrderStatus.DELIVERY_FAILED, OrderStatus.DISPUTED));
        map.put(OrderStatus.DELIVERED, Set.of(OrderStatus.COMPLETED, OrderStatus.DISPUTED));
        map.put(OrderStatus.CANCELLATION_REQUESTED, Set.of(OrderStatus.CANCELLED, OrderStatus.CONFIRMED, OrderStatus.DISPUTED));
        map.put(OrderStatus.ON_HOLD, Set.of(OrderStatus.CONFIRMED, OrderStatus.PREPARING, OrderStatus.READY_FOR_PICKUP,
                OrderStatus.PICKUP_SCHEDULED, OrderStatus.CANCELLED, OrderStatus.DISPUTED));
        map.put(OrderStatus.DELIVERY_FAILED, Set.of(OrderStatus.PICKUP_SCHEDULED, OrderStatus.DISPUTED, OrderStatus.CANCELLED));
        map.put(OrderStatus.DISPUTED, Set.of(OrderStatus.ON_HOLD, OrderStatus.CANCELLED, OrderStatus.COMPLETED));
        map.put(OrderStatus.COMPLETED, Set.of());
        map.put(OrderStatus.CANCELLED, Set.of());
        return map;
    }

    @Transactional
    public Order transition(Order order, OrderStatus nextStatus, User actorUser, UserRole actorRole, String note) {
        OrderStatus current = order.getStatus();
        Set<OrderStatus> allowed = ALLOWED_TRANSITIONS.getOrDefault(current, Set.of());
        if (!allowed.contains(nextStatus)) {
            throw new IllegalStateException("Invalid order status transition from " + current + " to " + nextStatus);
        }

        if (actorRole == UserRole.FARMER && !FARMER_TARGETS.contains(nextStatus)) {
            throw new AccessDeniedException("Farmers cannot transition order status to " + nextStatus);
        }
        if (actorRole == UserRole.BUYER && !BUYER_TARGETS.contains(nextStatus)) {
            throw new AccessDeniedException("Buyers cannot transition order status to " + nextStatus);
        }

        if (nextStatus == OrderStatus.CANCELLED) {
            for (OrderItem item : order.getItems()) {
                if (item.getSupplyListing() != null) {
                    supplyReservationService.releaseSupply(
                            item.getSupplyListing().getId(),
                            item.getQuantity(),
                            item.getUnit()
                    );
                }
            }
        }

        Instant now = Instant.now();
        order.setStatus(nextStatus);
        if (nextStatus == OrderStatus.CONFIRMED && order.getConfirmedAt() == null) {
            order.setConfirmedAt(now);
        } else if (nextStatus == OrderStatus.DELIVERED && order.getDeliveredAt() == null) {
            order.setDeliveredAt(now);
        } else if (nextStatus == OrderStatus.COMPLETED && order.getCompletedAt() == null) {
            order.setCompletedAt(now);
        } else if (nextStatus == OrderStatus.CANCELLED && order.getCancelledAt() == null) {
            order.setCancelledAt(now);
        }
        order = orderRepository.save(order);

        OrderStatusHistory history = new OrderStatusHistory();
        history.setOrder(order);
        history.setPreviousStatus(current);
        history.setNewStatus(nextStatus);
        history.setChangedByUser(actorUser);
        history.setNote(note != null && !note.isBlank() ? note.trim() : "Status updated to " + nextStatus);
        historyRepository.save(history);

        // Notify counterparty
        User counterparty = actorRole == UserRole.BUYER
                ? order.getItems().stream()
                        .filter(i -> i.getSupplyListing() != null)
                        .findFirst()
                        .map(i -> i.getSupplyListing().getFarmer().getRoleAccount().getUser())
                        .orElse(null)
                : order.getBuyer().getRoleAccount().getUser();
        // Commented by agent, reason: Guard against null supplyListing on order item when resolving farmer counterparty
        // User counterparty = actorRole == UserRole.BUYER
        //         ? order.getItems().stream().findFirst().map(i -> i.getSupplyListing().getFarmer().getRoleAccount().getUser()).orElse(null)
        //         : order.getBuyer().getRoleAccount().getUser();
        // End commented by agent
        if (nextStatus == OrderStatus.CANCELLED && order.getRequirement() != null) {
            requirementFulfillmentService.syncRequirementFulfillment(order.getRequirement().getId());
        }
        if (counterparty != null) {
            Notification n = new Notification();
            n.setUser(counterparty);
            n.setChannel(NotificationChannel.IN_APP);
            n.setNotificationType("ORDER_" + nextStatus.name());
            n.setTitle("Order " + order.getOrderNumber() + " updated: " + nextStatus.name());
            n.setBody(history.getNote());
            n.setPayloadJson("{\"orderId\":" + order.getId() + ",\"status\":\"" + nextStatus.name() + "\"}");
            n.setDeliveryStatus(NotificationDeliveryStatus.SENT);
            notificationRepository.save(n);
        }

        AuditLog audit = new AuditLog();
        audit.setActorUser(actorUser);
        audit.setAction("ORDER_STATUS_" + nextStatus.name());
        audit.setEntityType("ORDER");
        audit.setEntityId(order.getId());
        audit.setMetadataJson("{\"from\":\"" + current.name() + "\",\"to\":\"" + nextStatus.name() + "\"}");
        auditLogRepository.save(audit);

        return order;
    }
}
