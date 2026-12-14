package com.kisannexus.orders;

import com.kisannexus.audit.AuditLog;
import com.kisannexus.audit.AuditLogRepository;
import com.kisannexus.authorization.DomainIdentityResolver;
import com.kisannexus.buyers.Buyer;
import com.kisannexus.common.enums.*;
import com.kisannexus.common.storage.PrivateStorageService;
import com.kisannexus.common.util.UnitConverter;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.dto.FarmerStage7Dtos.*;
import com.kisannexus.logistics.Shipment;
import com.kisannexus.logistics.ShipmentEvent;
import com.kisannexus.logistics.ShipmentEventRepository;
import com.kisannexus.logistics.ShipmentRepository;
import com.kisannexus.notifications.Notification;
import com.kisannexus.notifications.NotificationRepository;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Service
public class FarmerOrderFulfilmentService {

    public record IssueEvidenceContent(byte[] bytes, String contentType) {
    }

    private final DomainIdentityResolver domainIdentityResolver;
    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository statusHistoryRepository;
    private final OrderPreparationRepository preparationRepository;
    private final ShipmentRepository shipmentRepository;
    private final ShipmentEventRepository shipmentEventRepository;
    private final OrderIssueRepository issueRepository;
    private final OrderIssueEventRepository issueEventRepository;
    private final OfferHistoryRepository offerHistoryRepository;
    private final OrderStateTransitionService transitionService;
    private final PrivateStorageService storageService;
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;

    public FarmerOrderFulfilmentService(
            DomainIdentityResolver domainIdentityResolver,
            OrderRepository orderRepository,
            OrderStatusHistoryRepository statusHistoryRepository,
            OrderPreparationRepository preparationRepository,
            ShipmentRepository shipmentRepository,
            ShipmentEventRepository shipmentEventRepository,
            OrderIssueRepository issueRepository,
            OrderIssueEventRepository issueEventRepository,
            OfferHistoryRepository offerHistoryRepository,
            OrderStateTransitionService transitionService,
            PrivateStorageService storageService,
            NotificationRepository notificationRepository,
            UserRepository userRepository,
            AuditLogRepository auditLogRepository
    ) {
        this.domainIdentityResolver = domainIdentityResolver;
        this.orderRepository = orderRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.preparationRepository = preparationRepository;
        this.shipmentRepository = shipmentRepository;
        this.shipmentEventRepository = shipmentEventRepository;
        this.issueRepository = issueRepository;
        this.issueEventRepository = issueEventRepository;
        this.offerHistoryRepository = offerHistoryRepository;
        this.transitionService = transitionService;
        this.storageService = storageService;
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
    }

    // -------------------------------------------------------------------------
    // Orders Overview & Detail (Shared Order Record for Farmer & Buyer)
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('order:read:own')")
    public OrdersDashboardResponse getFarmerOrdersDashboard(AuthenticatedPrincipal principal) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        List<Order> orders = orderRepository.findDistinctByFarmerRoleAccountId(farmer.getRoleAccount().getId());
        orders.sort(Comparator.comparing((Order o) -> o.getPlacedAt()).reversed());
        return buildDashboard(orders, false);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('order:read:own')")
    public OrdersDashboardResponse getBuyerOrdersDashboard(AuthenticatedPrincipal principal) {
        Buyer buyer = domainIdentityResolver.requireActiveBuyer(principal);
        List<Order> orders = orderRepository.findByBuyerRoleAccountId(buyer.getRoleAccount().getId());
        orders.sort(Comparator.comparing((Order o) -> o.getPlacedAt()).reversed());
        return buildDashboard(orders, true);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('order:read:own')")
    public OrderDetailDto getOrderDetailForFarmer(AuthenticatedPrincipal principal, Long orderId) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        Order order = requireFarmerOrder(orderId, farmer);
        return toOrderDetailDto(order, false);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('order:read:own')")
    public OrderDetailDto getOrderDetailForBuyer(AuthenticatedPrincipal principal, Long orderId) {
        Buyer buyer = domainIdentityResolver.requireActiveBuyer(principal);
        Order order = orderRepository.findByIdAndBuyerRoleAccountId(orderId, buyer.getRoleAccount().getId())
                .orElseThrow(() -> new AccessDeniedException("Order is not accessible"));
        return toOrderDetailDto(order, true);
    }

    @Transactional
    @PreAuthorize("hasAuthority('order:cancel:own')")
    public OrderDetailDto buyerCancelOrder(AuthenticatedPrincipal principal, Long orderId) {
        Buyer buyer = domainIdentityResolver.requireActiveBuyer(principal);
        Order order = orderRepository.findByIdAndBuyerRoleAccountId(orderId, buyer.getRoleAccount().getId())
                .orElseThrow(() -> new AccessDeniedException("Order is not accessible"));

        OrderStatus nextStatus;
        String note;
        if (order.getStatus() == OrderStatus.PENDING) {
            nextStatus = OrderStatus.CANCELLED;
            note = "Buyer cancelled the order before supplier confirmation";
        } else if (Set.of(
                OrderStatus.CONFIRMED,
                OrderStatus.PREPARING,
                OrderStatus.READY_FOR_PICKUP,
                OrderStatus.PICKUP_SCHEDULED
        ).contains(order.getStatus())) {
            nextStatus = OrderStatus.CANCELLATION_REQUESTED;
            note = "Buyer requested order cancellation";
        } else {
            throw new IllegalStateException("Order cannot be cancelled in its current status");
        }

        User buyerUser = userRepository.findById(principal.userId()).orElseThrow();
        order = transitionService.transition(order, nextStatus, buyerUser, UserRole.BUYER, note);
        if (nextStatus == OrderStatus.CANCELLED) {
            cancelOrderShipments(orderId);
        }
        return toOrderDetailDto(order, true);
    }

    // -------------------------------------------------------------------------
    // Order Preparation (Farmer)
    // -------------------------------------------------------------------------

    @Transactional
    @PreAuthorize("hasAuthority('order:status:farmer')")
    public OrderDetailDto updateOrderPreparation(
            AuthenticatedPrincipal principal,
            Long orderId,
            UpdatePreparationRequest request
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        final Order initialOrder = requireFarmerOrder(orderId, farmer);
        Order order = initialOrder;

        if (order.getStatus() == OrderStatus.CANCELLED || order.getStatus() == OrderStatus.COMPLETED) {
            throw new IllegalStateException("Cannot update preparation for a cancelled or completed order");
        }

        BigDecimal confirmedQty = order.getItems().stream()
                .map(item -> item.getQuantity())
                .reduce(BigDecimal.ZERO, (a, b) -> a.add(b));
        if (request.preparedQuantity().compareTo(confirmedQty) > 0) {
            throw new IllegalArgumentException("Prepared quantity (" + request.preparedQuantity()
                    + ") cannot exceed confirmed order quantity (" + confirmedQty + ")");
        }

        OrderPreparation prep = preparationRepository.findByOrderIdAndFarmerId(order.getId(), farmer.getId())
                .orElseGet(() -> {
                    OrderPreparation p = new OrderPreparation();
                    p.setOrder(initialOrder);
                    p.setFarmer(farmer);
                    p.setUnit(initialOrder.getItems().get(0).getUnit());
                    return p;
                });

        prep.setPreparedQuantity(request.preparedQuantity());
        prep.setQualityGradeConfirmed(request.qualityGradeConfirmed());
        prep.setPackagingNotes(trimToNull(request.packagingNotes()));
        prep.setPreparationStatus(request.preparationStatus());
        prep.setRemarks(trimToNull(request.remarks()));
        if (request.preparationStatus() == PreparationStatus.READY && prep.getReadyAt() == null) {
            prep.setReadyAt(Instant.now());
        }
        preparationRepository.save(prep);

        User actor = userRepository.findById(principal.userId()).orElseThrow();
        if (request.preparationStatus() == PreparationStatus.IN_PROGRESS && order.getStatus() == OrderStatus.CONFIRMED) {
            transitionService.transition(order, OrderStatus.PREPARING, actor, UserRole.FARMER,
                    "Produce preparation started (" + request.preparedQuantity() + " " + prep.getUnit() + ")");
        } else if (request.preparationStatus() == PreparationStatus.READY
                && (order.getStatus() == OrderStatus.CONFIRMED || order.getStatus() == OrderStatus.PREPARING)) {
            if (order.getStatus() == OrderStatus.CONFIRMED) {
                order = transitionService.transition(order, OrderStatus.PREPARING, actor, UserRole.FARMER, "Preparation started");
            }
            order = transitionService.transition(order, OrderStatus.READY_FOR_PICKUP, actor, UserRole.FARMER,
                    "Order prepared and marked ready for pickup (" + request.preparedQuantity() + " " + prep.getUnit() + ")");
        }

        recordAudit(actor, "ORDER_PREPARATION_UPDATED", "ORDER", order.getId());
        return toOrderDetailDto(order, false);
    }

    // -------------------------------------------------------------------------
    // Pickup Scheduling & Delivery Tracking / Confirmation
    // -------------------------------------------------------------------------

    @Transactional
    @PreAuthorize("hasAnyAuthority('order:status:farmer', 'order:create')")
    public OrderDetailDto schedulePickup(
            AuthenticatedPrincipal principal,
            Long orderId,
            SchedulePickupRequest request
    ) {
        User actor = userRepository.findById(principal.userId()).orElseThrow();
        UserRole role = UserRole.valueOf(principal.activeRole());
        if (role != UserRole.BUYER && role != UserRole.FARMER) {
            throw new AccessDeniedException("Only the buyer or responsible farmer can arrange pickup");
        }
        final Order initialOrder = requireParticipantOrder(orderId, principal, role);
        Order order = initialOrder;

        if (!Set.of(OrderStatus.CONFIRMED, OrderStatus.AGGREGATING, OrderStatus.PREPARING,
                OrderStatus.READY_FOR_PICKUP, OrderStatus.PICKUP_SCHEDULED, OrderStatus.DELIVERY_FAILED).contains(order.getStatus())) {
            throw new IllegalStateException("Cannot schedule pickup for order in status " + order.getStatus());
        }
        if (!request.plannedPickupAt().isAfter(Instant.now())) {
            throw new IllegalArgumentException("Pickup must be scheduled for a future time");
        }
        if (request.estimatedDeliveryAt() != null
                && !request.estimatedDeliveryAt().isAfter(request.plannedPickupAt())) {
            throw new IllegalArgumentException("Estimated delivery must be after the planned pickup");
        }

        Shipment shipment = shipmentRepository.findByOrderId(order.getId()).stream().findFirst()
                .orElseGet(() -> {
                    Shipment s = new Shipment();
                    s.setOrder(initialOrder);
                    s.setOrigin("Pickup location not recorded");
                    s.setDestination(initialOrder.getDeliveryAddressSnapshot());
                    return s;
                });

        PickupStatus existingPickupStatus = shipment.getPickupStatus();
        if (role == UserRole.BUYER && existingPickupStatus == PickupStatus.CONFIRMED) {
            throw new IllegalStateException("A confirmed pickup must be rescheduled by the supplier");
        }
        boolean isReschedule = existingPickupStatus == PickupStatus.RESCHEDULE_REQUESTED
                || (role == UserRole.BUYER && existingPickupStatus == PickupStatus.REQUESTED)
                || (role == UserRole.FARMER && existingPickupStatus == PickupStatus.CONFIRMED);
        if (isReschedule) {
            shipment.setRescheduleCount((shipment.getRescheduleCount() != null ? shipment.getRescheduleCount() : 0) + 1);
        }
        shipment.setPlannedPickupAt(request.plannedPickupAt());
        shipment.setPickupWindow(request.pickupWindow().trim());
        shipment.setCollectionCentre(trimToNull(request.collectionCentre()));
        shipment.setPickupInstructions(trimToNull(request.pickupInstructions()));
        boolean buyerRequest = role == UserRole.BUYER;
        if (buyerRequest) {
            shipment.setPickupStatus(isReschedule ? PickupStatus.RESCHEDULE_REQUESTED : PickupStatus.REQUESTED);
        } else {
            shipment.setCarrierName(trimToNull(request.carrierName()));
            shipment.setVehicleType(trimToNull(request.vehicleType()));
            shipment.setVehicleNumber(trimToNull(request.vehicleNumber()));
            shipment.setEstimatedDeliveryAt(request.estimatedDeliveryAt());
            shipment.setPickupStatus(PickupStatus.CONFIRMED);
            shipment.setShipmentStatus(ShipmentStatus.PICKUP_SCHEDULED);
        }
        shipment = shipmentRepository.save(shipment);

        ShipmentEvent ev = new ShipmentEvent();
        ev.setShipment(shipment);
        ev.setEventType(buyerRequest
                ? (isReschedule ? ShipmentEventType.PICKUP_RESCHEDULE_REQUESTED : ShipmentEventType.PICKUP_REQUESTED)
                : (isReschedule ? ShipmentEventType.PICKUP_RESCHEDULED : ShipmentEventType.PICKUP_CONFIRMED));
        ev.setLocationText(shipment.getCollectionCentre() != null ? shipment.getCollectionCentre() : shipment.getOrigin());
        ev.setDescription((buyerRequest
                ? (isReschedule ? "Pickup reschedule requested: " : "Pickup requested: ")
                : (isReschedule ? "Pickup rescheduled and confirmed: " : "Pickup scheduled and confirmed: "))
                + shipment.getPickupWindow() + " (" + shipment.getPlannedPickupAt() + ")");
        ev.setCreatedByUser(actor);
        shipmentEventRepository.save(ev);

        if (role == UserRole.FARMER
                && (order.getStatus() == OrderStatus.CONFIRMED
                || order.getStatus() == OrderStatus.PREPARING
                || order.getStatus() == OrderStatus.READY_FOR_PICKUP
                || order.getStatus() == OrderStatus.DELIVERY_FAILED)) {
            if (order.getStatus() == OrderStatus.CONFIRMED) {
                order = transitionService.transition(order, OrderStatus.PREPARING, actor, UserRole.FARMER, "Preparing for pickup");
            }
            if (order.getStatus() == OrderStatus.PREPARING) {
                order = transitionService.transition(order, OrderStatus.READY_FOR_PICKUP, actor, UserRole.FARMER, "Ready for pickup");
            }
            order = transitionService.transition(order, OrderStatus.PICKUP_SCHEDULED, actor, UserRole.FARMER,
                    "Pickup scheduled for " + shipment.getPickupWindow());
        } else if (role == UserRole.BUYER) {
            notifyCounterparty(order, role, buyerRequest ? "PICKUP_REQUESTED" : "PICKUP_CONFIRMED",
                    (buyerRequest ? "Pickup requested for " : "Pickup confirmed for ") + order.getOrderNumber(),
                    "Window: " + shipment.getPickupWindow());
        }

        if (role == UserRole.FARMER) {
            notifyCounterparty(order, role, isReschedule ? "PICKUP_RESCHEDULED" : "PICKUP_CONFIRMED",
                    (isReschedule ? "Pickup rescheduled for " : "Pickup confirmed for ") + order.getOrderNumber(),
                    "Window: " + shipment.getPickupWindow());
        }
        recordAudit(actor, isReschedule ? "PICKUP_RESCHEDULED" : "PICKUP_SCHEDULED", "ORDER", order.getId());
        return toOrderDetailDto(order, role == UserRole.BUYER);
    }

    @Transactional
    @PreAuthorize("hasAnyAuthority('order:status:farmer', 'order:create')")
    public OrderDetailDto cancelPickup(AuthenticatedPrincipal principal, Long orderId) {
        UserRole role = UserRole.valueOf(principal.activeRole());
        if (role != UserRole.BUYER && role != UserRole.FARMER) {
            throw new AccessDeniedException("Only the buyer or responsible farmer can cancel pickup");
        }
        Order order = requireParticipantOrder(orderId, principal, role);
        Shipment shipment = shipmentRepository.findByOrderId(orderId).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("Pickup request not found"));
        PickupStatus pickupStatus = shipment.getPickupStatus();
        boolean buyerCanCancel = role == UserRole.BUYER
                && (pickupStatus == PickupStatus.REQUESTED || pickupStatus == PickupStatus.RESCHEDULE_REQUESTED);
        boolean farmerCanCancel = role == UserRole.FARMER && pickupStatus == PickupStatus.CONFIRMED;
        if (!buyerCanCancel && !farmerCanCancel) {
            throw new IllegalStateException("Pickup cannot be cancelled in its current state");
        }

        User actor = userRepository.findById(principal.userId()).orElseThrow();
        shipment.setPickupStatus(PickupStatus.CANCELLED);
        if (shipment.getShipmentStatus() == ShipmentStatus.PICKUP_SCHEDULED) {
            shipment.setShipmentStatus(ShipmentStatus.PLANNED);
        }
        shipmentRepository.save(shipment);
        if (role == UserRole.FARMER && order.getStatus() == OrderStatus.PICKUP_SCHEDULED) {
            order = transitionService.transition(order, OrderStatus.READY_FOR_PICKUP, actor, role,
                    "Pickup arrangement cancelled");
        }

        ShipmentEvent event = new ShipmentEvent();
        event.setShipment(shipment);
        event.setEventType(ShipmentEventType.PICKUP_CANCELLED);
        event.setLocationText(shipment.getCollectionCentre());
        event.setDescription("Pickup cancelled by " + role.name());
        event.setCreatedByUser(actor);
        shipmentEventRepository.save(event);

        notifyCounterparty(order, role, "PICKUP_CANCELLED", "Pickup cancelled for " + order.getOrderNumber(),
                "The pickup arrangement was cancelled by the " + role.name().toLowerCase(Locale.ROOT) + ".");
        recordAudit(actor, "PICKUP_CANCELLED", "ORDER", order.getId());
        return toOrderDetailDto(order, role == UserRole.BUYER);
    }

    @Transactional
    @PreAuthorize("hasAuthority('order:status:farmer')")
    public OrderDetailDto recordDeliveryMilestone(
            AuthenticatedPrincipal principal,
            Long orderId,
            DeliveryMilestoneRequest request,
            MultipartFile proofFile
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        Order order = requireFarmerOrder(orderId, farmer);
        User actor = userRepository.findById(principal.userId()).orElseThrow();

        if (order.getStatus() == OrderStatus.PENDING
                || order.getStatus() == OrderStatus.CANCELLED
                || order.getStatus() == OrderStatus.COMPLETED
                || order.getStatus() == OrderStatus.DISPUTED) {
            throw new IllegalStateException("Cannot record delivery milestone for order in status " + order.getStatus());
        }

        Shipment shipment = shipmentRepository.findByOrderId(order.getId()).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("Shipment record missing for order"));

        Instant now = Instant.now();
        if (proofFile != null && !proofFile.isEmpty()) {
            PrivateStorageService.StoredHashedFileResult stored = storageService.storeHashedDocument(proofFile, "delivery-proofs");
            shipment.setDeliveryProofStorageKey(stored.storageKey());
            shipment.setDeliveryProofContentType(stored.contentType());
        }

        if (request.deliveryRemarks() != null && !request.deliveryRemarks().isBlank()) {
            shipment.setDeliveryRemarks(request.deliveryRemarks().trim());
        }

        BigDecimal confirmedQty = order.getItems().stream()
                .map(item -> item.getQuantity())
                .reduce(BigDecimal.ZERO, (a, b) -> a.add(b));

        if (request.deliveredQuantity() != null) {
            if (request.deliveredQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Delivered quantity must be positive");
            }
            shipment.setDeliveredQuantity(request.deliveredQuantity());
            shipment.setQuantityDiscrepancy(confirmedQty.subtract(request.deliveredQuantity()));
        }

        switch (request.eventType()) {
            case PICKUP_STARTED -> {
                if (order.getStatus() != OrderStatus.READY_FOR_PICKUP && order.getStatus() != OrderStatus.PICKUP_SCHEDULED) {
                    throw new IllegalStateException("Cannot start pickup for order in status " + order.getStatus());
                }
            }
            case PICKED_UP -> {
                if (order.getStatus() != OrderStatus.READY_FOR_PICKUP && order.getStatus() != OrderStatus.PICKUP_SCHEDULED) {
                    throw new IllegalStateException("Cannot mark PICKED_UP from order status " + order.getStatus());
                }
                shipment.setActualPickupAt(now);
                shipment.setShipmentStatus(ShipmentStatus.IN_TRANSIT);
                shipment.setPickupStatus(PickupStatus.COMPLETED);
                order = transitionService.transition(order, OrderStatus.PICKED_UP, actor, UserRole.FARMER,
                        "Produce picked up");
            }
            case IN_TRANSIT, ARRIVED_HUB, OUT_FOR_DELIVERY -> {
                if (order.getStatus() != OrderStatus.PICKUP_SCHEDULED
                        && order.getStatus() != OrderStatus.PICKED_UP
                        && order.getStatus() != OrderStatus.DISPATCHED
                        && order.getStatus() != OrderStatus.IN_TRANSIT) {
                    throw new IllegalStateException("Cannot record transit milestone from order status " + order.getStatus());
                }
                if (shipment.getActualPickupAt() == null) {
                    shipment.setActualPickupAt(now);
                }
                shipment.setShipmentStatus(ShipmentStatus.IN_TRANSIT);
                shipment.setPickupStatus(PickupStatus.COMPLETED);
                if (order.getStatus() == OrderStatus.PICKUP_SCHEDULED) {
                    order = transitionService.transition(order, OrderStatus.PICKED_UP, actor, UserRole.FARMER, "Picked up");
                }
                if (order.getStatus() == OrderStatus.PICKED_UP || order.getStatus() == OrderStatus.DISPATCHED) {
                    order = transitionService.transition(order, OrderStatus.IN_TRANSIT, actor, UserRole.FARMER,
                            "Dispatched and in transit");
                }
            }
            case DELIVERED -> {
                if (order.getStatus() != OrderStatus.PICKUP_SCHEDULED
                        && order.getStatus() != OrderStatus.PICKED_UP
                        && order.getStatus() != OrderStatus.DISPATCHED
                        && order.getStatus() != OrderStatus.IN_TRANSIT) {
                    throw new IllegalStateException("Cannot mark DELIVERED from order status " + order.getStatus());
                }
                shipment.setDeliveredAt(now);
                shipment.setShipmentStatus(ShipmentStatus.DELIVERED);
                shipment.setPickupStatus(PickupStatus.COMPLETED);
                if (order.getStatus() == OrderStatus.PICKUP_SCHEDULED) {
                    order = transitionService.transition(order, OrderStatus.PICKED_UP, actor, UserRole.FARMER, "Picked up");
                }
                if (order.getStatus() == OrderStatus.PICKED_UP || order.getStatus() == OrderStatus.DISPATCHED) {
                    order = transitionService.transition(order, OrderStatus.IN_TRANSIT, actor, UserRole.FARMER, "In transit");
                }
                if (order.getStatus() == OrderStatus.IN_TRANSIT) {
                    order = transitionService.transition(order, OrderStatus.DELIVERED, actor, UserRole.FARMER,
                            "Delivered — awaiting buyer confirmation");
                }
            }
            case DELAY_REPORTED -> {
                if (order.getStatus() == OrderStatus.DELIVERED || order.getStatus() == OrderStatus.DELIVERY_FAILED) {
                    throw new IllegalStateException("Cannot report delay for order in status " + order.getStatus());
                }
                shipment.setShipmentStatus(ShipmentStatus.DELAYED);
            }
            case PICKUP_REQUESTED, PICKUP_RESCHEDULE_REQUESTED, PICKUP_CONFIRMED,
                    PICKUP_RESCHEDULED, PICKUP_CANCELLED ->
                    throw new IllegalArgumentException("Pickup events must use the pickup coordination workflow");
            case CREATED, PICKUP_SCHEDULED ->
                    throw new IllegalStateException("Use pickup scheduling endpoint for " + request.eventType() + " events");
            case CANCELLED ->
                    throw new IllegalStateException("Use order cancellation workflow instead of shipment cancellation milestone");
        }
        shipment = shipmentRepository.save(shipment);

        ShipmentEvent ev = new ShipmentEvent();
        ev.setShipment(shipment);
        ev.setEventType(request.eventType());
        ev.setLocationText(trimToNull(request.locationText()) != null ? trimToNull(request.locationText()) : shipment.getOrigin());
        ev.setDescription(trimToNull(request.description()) != null ? trimToNull(request.description()) : request.eventType().name());
        ev.setCreatedByUser(actor);
        shipmentEventRepository.save(ev);

        recordAudit(actor, "DELIVERY_MILESTONE_" + request.eventType().name(), "ORDER", order.getId());
        notifyCounterparty(order, UserRole.FARMER, "DELIVERY_" + request.eventType().name(),
                "Delivery update for " + order.getOrderNumber(),
                request.description() != null && !request.description().isBlank()
                        ? request.description().trim() : request.eventType().name().replace('_', ' '));
        return toOrderDetailDto(order, false);
    }

    @Transactional
    @PreAuthorize("hasRole('BUYER')")
    public OrderDetailDto buyerConfirmDeliveryReceipt(
            AuthenticatedPrincipal principal,
            Long orderId,
            ConfirmDeliveryReceiptRequest request
    ) {
        Buyer buyer = domainIdentityResolver.requireActiveBuyer(principal);
        Order order = orderRepository.findByIdAndBuyerRoleAccountId(orderId, buyer.getRoleAccount().getId())
                .orElseThrow(() -> new AccessDeniedException("Order is not accessible"));

        // Commented by agent, reason: Enforce strict IN_TRANSIT -> DELIVERED -> Buyer confirms receipt -> COMPLETED rule; reject confirming receipt on IN_TRANSIT orders
        // if (order.getStatus() != OrderStatus.DELIVERED && order.getStatus() != OrderStatus.IN_TRANSIT) {
        //     throw new IllegalStateException("Order must be IN_TRANSIT or DELIVERED before buyer confirmation");
        // }
        // End commented by agent
        if (order.getStatus() != OrderStatus.DELIVERED) {
            throw new IllegalStateException("Order must be DELIVERED before buyer delivery confirmation");
        }
        if (order.getItems().isEmpty()) {
            throw new IllegalStateException("Order has no items to confirm delivery");
        }
        QuantityUnit primaryUnit = order.getItems().get(0).getUnit();
        BigDecimal confirmedQty = BigDecimal.ZERO;
        for (OrderItem item : order.getItems()) {
            if (!UnitConverter.areCompatible(item.getUnit(), primaryUnit)) {
                throw new IllegalStateException(
                        "Order items use incompatible units; record delivery quantities per item instead");
            }
            confirmedQty = confirmedQty.add(UnitConverter.convert(item.getQuantity(), item.getUnit(), primaryUnit));
        }
        // Commented by agent, reason: Support multi-item orders with compatible units and retain unit-safe quantity sum
        // if (order.getItems().size() != 1) {
        //     throw new IllegalStateException(
        //             "Order-level delivery confirmation supports one order item only; record quantities per item instead");
        // }
        // End commented by agent

        User buyerUser = userRepository.findById(principal.userId()).orElseThrow();
        Shipment shipment = shipmentRepository.findByOrderId(order.getId()).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("Shipment record missing"));

        Instant now = Instant.now();
        // Commented by agent, reason: Compute confirmedQty above using unit-normalized sum across order items
        // BigDecimal confirmedQty = order.getItems().stream()
        //         .map(item -> item.getQuantity())
        //         .reduce(BigDecimal.ZERO, (a, b) -> a.add(b));
        // End commented by agent

        shipment.setDeliveredQuantity(request.deliveredQuantity());
        shipment.setQuantityDiscrepancy(confirmedQty.subtract(request.deliveredQuantity()));
        if (trimToNull(request.deliveryRemarks()) != null) {
            shipment.setDeliveryRemarks(trimToNull(request.deliveryRemarks()));
        }
        shipment.setDeliveredAt(shipment.getDeliveredAt() != null ? shipment.getDeliveredAt() : now);
        shipment.setShipmentStatus(ShipmentStatus.DELIVERED);
        shipment.setReceiverConfirmedByUser(buyerUser);
        shipment.setReceiverConfirmedAt(now);
        shipmentRepository.save(shipment);

        // Commented by agent, reason: Only DELIVERED orders may transition to COMPLETED upon buyer confirmation
        // if (order.getStatus() == OrderStatus.IN_TRANSIT) {
        //     order = transitionService.transition(order, OrderStatus.DELIVERED, buyerUser, UserRole.BUYER,
        //             "Delivered per buyer confirmation");
        // }
        // End commented by agent
        order = transitionService.transition(order, OrderStatus.COMPLETED, buyerUser, UserRole.BUYER,
                "Buyer confirmed receipt of " + request.deliveredQuantity() + " " + order.getItems().get(0).getUnit());

        recordAudit(buyerUser, "BUYER_CONFIRMED_RECEIPT", "ORDER", order.getId());
        return toOrderDetailDto(order, true);
    }

    @Transactional
    @PreAuthorize("hasAnyAuthority('order:status:farmer', 'order:cancel:own')")
    public OrderDetailDto transitionOrderStatus(
            AuthenticatedPrincipal principal,
            Long orderId,
            OrderStatusUpdateRequest request
    ) {
        UserRole role = UserRole.valueOf(principal.activeRole());
        Order order = requireParticipantOrder(orderId, principal, role);
        User actor = userRepository.findById(principal.userId()).orElseThrow();
        order = transitionService.transition(order, request.nextStatus(), actor, role, request.note());
        if (request.nextStatus() == OrderStatus.CANCELLED) {
            cancelOrderShipments(orderId);
            // Commented by agent, reason: Reuse cancelOrderShipments helper across cancellation endpoints
            // shipmentRepository.findByOrderId(orderId).forEach(shipment -> {
            //     shipment.setShipmentStatus(ShipmentStatus.CANCELLED);
            //     shipment.setPickupStatus(PickupStatus.CANCELLED);
            //     shipmentRepository.save(shipment);
            // });
            // End commented by agent
        }
        return toOrderDetailDto(order, role == UserRole.BUYER);
    }

    // -------------------------------------------------------------------------
    // Order Issues & Disputes
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('order:read:own')")
    public List<OrderIssueDto> listFarmerIssues(AuthenticatedPrincipal principal) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        return issueRepository.findByFarmerIdWithDetails(farmer.getId()).stream()
                .map(this::toIssueDto)
                .toList();
    }

    @Transactional
    @PreAuthorize("hasAuthority('order:read:own')")
    public OrderIssueDto reportIssue(
            AuthenticatedPrincipal principal,
            Long orderId,
            CreateOrderIssueRequest request,
            MultipartFile evidenceFile
    ) {
        UserRole role = UserRole.valueOf(principal.activeRole());
        Order order = requireParticipantOrder(orderId, principal, role);
        User actor = userRepository.findById(principal.userId()).orElseThrow();

        OrderIssue issue = new OrderIssue();
        issue.setOrder(order);
        issue.setReportedByUser(actor);
        issue.setReportedByRole(role.name());
        issue.setCategory(request.category());
        issue.setDescription(request.description().trim());
        issue.setStatus(OrderIssueStatus.SUBMITTED);

        if (evidenceFile != null && !evidenceFile.isEmpty()) {
            PrivateStorageService.StoredHashedFileResult stored = storageService.storeHashedDocument(evidenceFile, "order-issues");
            issue.setEvidenceStorageKey(stored.storageKey());
            issue.setEvidenceContentType(stored.contentType());
        }
        issue = issueRepository.save(issue);

        OrderIssueEvent ev = new OrderIssueEvent();
        ev.setIssue(issue);
        ev.setActorUser(actor);
        ev.setActorRole(role.name());
        ev.setStatus(OrderIssueStatus.SUBMITTED);
        ev.setNote(request.description().trim());
        issueEventRepository.save(ev);

        notifyCounterparty(order, role, "ORDER_ISSUE_REPORTED",
                "Issue reported on order " + order.getOrderNumber(),
                request.category().name() + ": " + request.description().trim());

        recordAudit(actor, "ORDER_ISSUE_REPORTED", "ORDER_ISSUE", issue.getId());
        return toIssueDto(issue);
    }

    @Transactional
    @PreAuthorize("hasAnyAuthority('order:read:own', 'admin:orders:manage')")
    public OrderIssueDto updateOrResolveIssue(
            AuthenticatedPrincipal principal,
            Long issueId,
            ResolveOrderIssueRequest request
    ) {
        OrderIssue issue = issueRepository.findById(issueId)
                .orElseThrow(() -> new IllegalArgumentException("Order issue not found"));
        UserRole role = UserRole.valueOf(principal.activeRole());
        if (role != UserRole.ADMIN) {
            requireParticipantOrder(issue.getOrder().getId(), principal, role);
            // Prevent one party from resolving/closing their own dispute independently
            if (Objects.equals(issue.getReportedByUser().getId(), principal.userId())
                    && (request.status() == OrderIssueStatus.RESOLVED
                    || request.status() == OrderIssueStatus.REJECTED
                    || request.status() == OrderIssueStatus.CLOSED)) {
                throw new AccessDeniedException("Reporting party cannot resolve their own order dispute independently");
            }
        }

        User actor = userRepository.findById(principal.userId()).orElseThrow();
        issue.setStatus(request.status());
        issue.setResolutionRemarks(request.resolutionRemarks().trim());
        if (request.status() == OrderIssueStatus.RESOLVED || request.status() == OrderIssueStatus.CLOSED) {
            issue.setResolvedByUser(actor);
            issue.setResolvedAt(Instant.now());
        }
        issue = issueRepository.save(issue);

        OrderIssueEvent ev = new OrderIssueEvent();
        ev.setIssue(issue);
        ev.setActorUser(actor);
        ev.setActorRole(role.name());
        ev.setStatus(request.status());
        ev.setNote(request.resolutionRemarks().trim());
        issueEventRepository.save(ev);

        recordAudit(actor, "ORDER_ISSUE_" + request.status().name(), "ORDER_ISSUE", issue.getId());
        notifyCounterparty(issue.getOrder(), role, "ORDER_ISSUE_UPDATED",
                "Issue updated on order " + issue.getOrder().getOrderNumber(),
                request.status().name().replace('_', ' ') + ": " + request.resolutionRemarks().trim());
        return toIssueDto(issue);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyAuthority('order:read:own', 'admin:orders:manage')")
    public PrivateStorageService.StoredHashedFileResult loadDeliveryProof(AuthenticatedPrincipal principal, Long orderId) {
        UserRole role = UserRole.valueOf(principal.activeRole());
        Order order = role == UserRole.ADMIN
                ? orderRepository.findById(orderId).orElseThrow(() -> new NoSuchElementException("Order not found"))
                : requireParticipantOrder(orderId, principal, role);
        Shipment shipment = shipmentRepository.findByOrderId(order.getId()).stream().findFirst()
                .orElseThrow(() -> new NoSuchElementException("Shipment not found"));
        if (shipment.getDeliveryProofStorageKey() == null) {
            throw new NoSuchElementException("Delivery proof not found");
        }
        String ext = resolveExtensionForContentType(shipment.getDeliveryProofContentType());
        // Commented by agent, reason: Resolve standard image and PDF extensions instead of falling back to .bin for images
        // String ext = "application/pdf".equalsIgnoreCase(shipment.getDeliveryProofContentType()) ? ".pdf" : ".bin";
        // End commented by agent
        return new PrivateStorageService.StoredHashedFileResult(
                shipment.getDeliveryProofStorageKey(),
                "delivery-proof-" + order.getId() + ext,
                shipment.getDeliveryProofContentType(),
                0L,
                ""
        );
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyAuthority('order:read:own', 'admin:orders:manage')")
    public PrivateStorageService.StoredHashedFileResult loadIssueEvidence(AuthenticatedPrincipal principal, Long issueId) {
        OrderIssue issue = issueRepository.findById(issueId)
                .orElseThrow(() -> new NoSuchElementException("Order issue not found"));
        UserRole role = UserRole.valueOf(principal.activeRole());
        if (role != UserRole.ADMIN) {
            requireParticipantOrder(issue.getOrder().getId(), principal, role);
        }
        if (issue.getEvidenceStorageKey() == null) {
            throw new NoSuchElementException("Order issue evidence not found");
        }
        String ext = resolveExtensionForContentType(issue.getEvidenceContentType());
        // Commented by agent, reason: Resolve standard image and PDF extensions instead of falling back to .bin for images
        // String ext = "application/pdf".equalsIgnoreCase(issue.getEvidenceContentType()) ? ".pdf" : ".bin";
        // End commented by agent
        return new PrivateStorageService.StoredHashedFileResult(
                issue.getEvidenceStorageKey(),
                "issue-evidence-" + issue.getId() + ext,
                issue.getEvidenceContentType(),
                0L,
                ""
        );
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private OrdersDashboardResponse buildDashboard(List<Order> orders, boolean buyerView) {
        int pending = 0, confirmed = 0, preparing = 0, pickupSched = 0, inTransit = 0,
                delivered = 0, completed = 0, cancelled = 0, attentionRequired = 0;
        List<OrderDetailDto> dtos = new ArrayList<>();
        for (Order o : orders) {
            switch (o.getStatus()) {
                case PENDING -> pending++;
                case CONFIRMED -> confirmed++;
                case PREPARING, READY_FOR_PICKUP, AGGREGATING -> preparing++;
                case PICKUP_SCHEDULED -> pickupSched++;
                case PICKED_UP, DISPATCHED, IN_TRANSIT -> inTransit++;
                case DELIVERED -> delivered++;
                case COMPLETED -> completed++;
                case CANCELLED -> cancelled++;
                case CANCELLATION_REQUESTED, DELIVERY_FAILED, DISPUTED, ON_HOLD -> attentionRequired++;
            }
            dtos.add(toOrderDetailDto(o, buyerView));
        }
        return new OrdersDashboardResponse(
                new OrdersOverviewSummaryDto(orders.size(), pending, confirmed, preparing,
                        pickupSched, inTransit, delivered, completed, cancelled, attentionRequired),
                dtos
        );
    }

    public OrderDetailDto toOrderDetailDto(Order o, boolean buyerView) {
        List<OrderItemDto> itemDtos = o.getItems().stream().map(i -> new OrderItemDto(
                i.getId(),
                i.getSupplyListing() != null ? i.getSupplyListing().getId() : null,
                i.getProductNameSnapshot(),
                i.getQualityGradeSnapshot(),
                i.getQuantity(),
                i.getUnit(),
                i.getUnitPrice(),
                i.getLineTotal()
        )).toList();

        List<OrderStatusHistoryDto> timeline = statusHistoryRepository
                .findByOrderIdOrderByChangedAtAsc(o.getId()).stream()
                .map(h -> new OrderStatusHistoryDto(
                        h.getId(),
                        h.getPreviousStatus(),
                        h.getNewStatus(),
                        h.getChangedByUser() != null ? h.getChangedByUser().getFullName() : "System",
                        buyerView ? null : h.getNote(),
                        h.getChangedAt()
                )).toList();

        BigDecimal confirmedQty = o.getItems().stream()
                .map(item -> item.getQuantity())
                .reduce(BigDecimal.ZERO, (a, b) -> a.add(b));

        OrderPreparationDto prepDto = preparationRepository.findByOrderId(o.getId()).stream().findFirst()
                .map(p -> new OrderPreparationDto(
                        p.getId(),
                        o.getId(),
                        confirmedQty,
                        p.getPreparedQuantity(),
                        p.getUnit(),
                        p.getQualityGradeConfirmed(),
                        p.getPackagingNotes(),
                        p.getPreparationStatus(),
                        p.getRemarks(),
                        p.getReadyAt(),
                        p.getUpdatedAt()
                )).orElse(null);

        ShipmentDto shipDto = shipmentRepository.findByOrderId(o.getId()).stream().findFirst()
                .map(s -> new ShipmentDto(
                        s.getId(),
                        o.getId(),
                        s.getTrackingReference(),
                        s.getShipmentStatus(),
                        s.getPickupStatus(),
                        buyerView ? null : s.getOrigin(),
                        s.getDestination(),
                        buyerView ? null : s.getCollectionCentre(),
                        s.getPickupWindow(),
                        buyerView ? null : s.getPickupInstructions(),
                        s.getCarrierName(),
                        s.getVehicleType(),
                        s.getVehicleNumber(),
                        s.getPlannedPickupAt(),
                        s.getActualPickupAt(),
                        s.getEstimatedDeliveryAt(),
                        s.getDeliveredAt(),
                        s.getRescheduleCount(),
                        s.getDeliveredQuantity(),
                        s.getQuantityDiscrepancy(),
                        buyerView ? null : s.getDeliveryRemarks(),
                        s.getDeliveryProofStorageKey() != null,
                        s.getReceiverConfirmedAt(),
                        shipmentEventRepository.findByShipmentIdOrderByEventTimeAsc(s.getId()).stream()
                                .map(e -> new ShipmentEventDto(
                                        e.getId(),
                                        e.getEventType(),
                                        e.getEventTime(),
                                        buyerView ? null : e.getLocationText(),
                                        buyerView ? null : e.getDescription(),
                                        e.getCreatedByUser() != null ? e.getCreatedByUser().getFullName() : "System"
                                )).toList()
                )).orElse(null);

        List<OrderIssueDto> issueDtos = issueRepository.findByOrderIdWithDetails(o.getId()).stream()
                .map(this::toIssueDto)
                .toList();

        List<OfferHistoryEventDto> negHistory = o.getSourceOfferId() != null
                ? offerHistoryRepository.findByOfferIdWithActorOrderByCreatedAtAsc(o.getSourceOfferId()).stream()
                .map(h -> new OfferHistoryEventDto(
                        h.getId(),
                        h.getActorRole(),
                        h.getActorUser() != null ? h.getActorUser().getFullName() : "System",
                        h.getEventType(),
                        h.getProposedPricePerUnit(),
                        h.getProposedQuantity(),
                        h.getUnit(),
                        h.getDeliveryTerms(),
                        h.getMessage(),
                        h.getCreatedAt()
                )).toList()
                : List.of();

        Buyer b = o.getBuyer();
        String buyerName = b.getOrganizationName() != null && !b.getOrganizationName().isBlank()
                ? b.getOrganizationName().trim() : b.getName();

        return new OrderDetailDto(
                o.getId(),
                o.getOrderNumber(),
                b.getId(),
                buyerName,
                b.getBuyerType(),
                o.getSourceOfferId(),
                o.getRequirement() != null ? o.getRequirement().getId() : null,
                o.getStatus(),
                o.getSubtotal(),
                o.getLogisticsFee(),
                o.getTotalAmount(),
                o.getCurrency(),
                o.getDeliveryAddressSnapshot(),
                o.getDeliveryTerms(),
                o.getPaymentTerms(),
                o.getPaymentStatus(),
                o.getExpectedPickupOrDeliveryDate(),
                o.getPlacedAt(),
                o.getConfirmedAt(),
                o.getDeliveredAt(),
                o.getCompletedAt(),
                o.getCancelledAt(),
                itemDtos,
                timeline,
                prepDto,
                shipDto,
                issueDtos,
                negHistory
        );
    }

    private OrderIssueDto toIssueDto(OrderIssue i) {
        List<OrderIssueEventDto> events = issueEventRepository
                .findByIssueIdWithActorOrderByCreatedAtAsc(i.getId()).stream()
                .map(e -> new OrderIssueEventDto(
                        e.getId(),
                        e.getActorRole(),
                        e.getActorUser() != null ? e.getActorUser().getFullName() : "System",
                        e.getStatus(),
                        e.getNote(),
                        e.getCreatedAt()
                )).toList();

        return new OrderIssueDto(
                i.getId(),
                i.getOrder().getId(),
                i.getOrder().getOrderNumber(),
                i.getReportedByRole(),
                i.getReportedByUser().getFullName(),
                i.getCategory(),
                i.getDescription(),
                i.getEvidenceStorageKey() != null,
                i.getStatus(),
                i.getResolutionRemarks(),
                i.getResolvedAt(),
                i.getCreatedAt(),
                i.getUpdatedAt(),
                events
        );
    }

    private Order requireFarmerOrder(Long orderId, Farmer farmer) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        boolean ownsItem = order.getItems().stream()
                .anyMatch(item -> item.getSupplyListing() != null
                        && Objects.equals(item.getSupplyListing().getFarmer().getId(), farmer.getId()));
        if (!ownsItem) {
            throw new AccessDeniedException("Order is not accessible to current farmer");
        }
        return order;
    }

    private Order requireParticipantOrder(Long orderId, AuthenticatedPrincipal principal, UserRole role) {
        if (role == UserRole.FARMER) {
            Farmer f = domainIdentityResolver.requireActiveFarmer(principal);
            return requireFarmerOrder(orderId, f);
        }
        if (role == UserRole.BUYER) {
            Buyer b = domainIdentityResolver.requireActiveBuyer(principal);
            return orderRepository.findByIdAndBuyerRoleAccountId(orderId, b.getRoleAccount().getId())
                    .orElseThrow(() -> new AccessDeniedException("Order is not accessible to current buyer"));
        }
        throw new AccessDeniedException("Order access denied");
    }

    private void cancelOrderShipments(Long orderId) {
        shipmentRepository.findByOrderId(orderId).forEach(shipment -> {
            shipment.setShipmentStatus(ShipmentStatus.CANCELLED);
            shipment.setPickupStatus(PickupStatus.CANCELLED);
            shipmentRepository.save(shipment);
        });
    }

    private String resolveExtensionForContentType(String contentType) {
        if (contentType == null) {
            return ".bin";
        }
        String normalized = contentType.trim().toLowerCase(Locale.ROOT);
        int semiIdx = normalized.indexOf(';');
        if (semiIdx >= 0) {
            normalized = normalized.substring(0, semiIdx).trim();
        }
        return switch (normalized) {
            case "application/pdf" -> ".pdf";
            case "image/jpeg", "image/jpg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> ".bin";
        };
    }

    private void notifyCounterparty(Order order, UserRole actorRole, String type, String title, String body) {
        User recipient = actorRole == UserRole.BUYER
                ? order.getItems().stream()
                        .filter(i -> i.getSupplyListing() != null)
                        .findFirst()
                        .map(i -> i.getSupplyListing().getFarmer().getRoleAccount().getUser())
                        .orElse(null)
                : order.getBuyer().getRoleAccount().getUser();
        // Commented by agent, reason: Guard against null supplyListing when notifying farmer counterparty
        // User recipient = actorRole == UserRole.BUYER
        //         ? order.getItems().stream().findFirst().map(i -> i.getSupplyListing().getFarmer().getRoleAccount().getUser()).orElse(null)
        //         : order.getBuyer().getRoleAccount().getUser();
        // End commented by agent
        if (recipient == null) return;
        Notification n = new Notification();
        n.setUser(recipient);
        n.setChannel(NotificationChannel.IN_APP);
        n.setNotificationType(type);
        n.setTitle(title);
        n.setBody(body);
        n.setPayloadJson("{\"orderId\":" + order.getId() + "}");
        n.setDeliveryStatus(NotificationDeliveryStatus.SENT);
        notificationRepository.save(n);
    }

    private void recordAudit(User actor, String action, String entityType, Long entityId) {
        AuditLog log = new AuditLog();
        log.setActorUser(actor);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        auditLogRepository.save(log);
    }

    private String trimToNull(String v) {
        if (v == null) return null;
        String t = v.trim();
        return t.isEmpty() ? null : t;
    }
}
