package com.kisannexus.orders;

import com.kisannexus.audit.AuditLog;
import com.kisannexus.audit.AuditLogRepository;
import com.kisannexus.common.enums.*;
import com.kisannexus.common.util.UnitConverter;
import com.kisannexus.logistics.Shipment;
import com.kisannexus.logistics.ShipmentEvent;
import com.kisannexus.logistics.ShipmentEventRepository;
import com.kisannexus.logistics.ShipmentRepository;
import com.kisannexus.notifications.Notification;
import com.kisannexus.notifications.NotificationRepository;
import com.kisannexus.supply.SupplyListing;
import com.kisannexus.supply.SupplyReservationService;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

@Service
public class OrderCreationService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderStatusHistoryRepository statusHistoryRepository;
    private final OrderPreparationRepository preparationRepository;
    private final ShipmentRepository shipmentRepository;
    private final ShipmentEventRepository shipmentEventRepository;
    private final OfferHistoryRepository offerHistoryRepository;
    private final SupplyReservationService supplyReservationService;
    private final NotificationRepository notificationRepository;
    private final AuditLogRepository auditLogRepository;
    private final BuyerOfferRepository buyerOfferRepository;
    private final UserRepository userRepository;
    private final RequirementFulfillmentService requirementFulfillmentService;

    public OrderCreationService(
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            OrderStatusHistoryRepository statusHistoryRepository,
            OrderPreparationRepository preparationRepository,
            ShipmentRepository shipmentRepository,
            ShipmentEventRepository shipmentEventRepository,
            OfferHistoryRepository offerHistoryRepository,
            SupplyReservationService supplyReservationService,
            NotificationRepository notificationRepository,
            AuditLogRepository auditLogRepository,
            BuyerOfferRepository buyerOfferRepository,
            UserRepository userRepository,
            RequirementFulfillmentService requirementFulfillmentService
    ) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.preparationRepository = preparationRepository;
        this.shipmentRepository = shipmentRepository;
        this.shipmentEventRepository = shipmentEventRepository;
        this.offerHistoryRepository = offerHistoryRepository;
        this.supplyReservationService = supplyReservationService;
        this.notificationRepository = notificationRepository;
        this.auditLogRepository = auditLogRepository;
        this.buyerOfferRepository = buyerOfferRepository;
        this.userRepository = userRepository;
        this.requirementFulfillmentService = requirementFulfillmentService;
    }

    /**
     * Atomically reserves supply quantity under row lock and creates a single CONFIRMED order
     * from a mutually accepted offer/negotiation.
     */
    @Transactional
    public Order createConfirmedOrderFromOffer(BuyerOffer offer, User actorUser) {
        if (offer.getCreatedOrderId() != null || orderRepository.existsBySourceOfferId(offer.getId())) {
            throw new IllegalStateException("Order has already been created for offer #" + offer.getId());
        }
        // Commented by agent, reason: Guard against duplicate order creation via both createdOrderId and repository existence check
        // if (offer.getCreatedOrderId() != null) {
        //     throw new IllegalStateException("Order has already been created for offer #" + offer.getId());
        // }
        // End commented by agent
        if (offer.getFarmerAcceptedAt() == null || offer.getBuyerAcceptedAt() == null) {
            throw new IllegalStateException("Both farmer and buyer acceptance are required before order confirmation");
        }

        Long offerId = offer.getId();
        Long actorUserId = actorUser != null ? actorUser.getId() : null;
        SupplyListing supply = offer.getSupplyListing();
        BigDecimal agreedQty = offer.getCurrentProposedQuantity();
        QuantityUnit agreedUnit = offer.getUnit();
        BigDecimal agreedPrice = offer.getCurrentProposedPrice();

        // Concurrency-safe pessimistic reservation on supply_listings (note: @Modifying clears persistence context)
        SupplyListing reservedSupply = supplyReservationService.reserveSupply(
                supply.getId(), agreedQty, agreedUnit);

        offer = buyerOfferRepository.findByIdWithOrderCreationDetails(offerId)
                .orElseThrow(() -> new IllegalStateException("Offer not found after supply reservation"));
        actorUser = actorUserId != null ? userRepository.findById(actorUserId).orElse(actorUser) : null;

        BigDecimal lineTotal = agreedQty.multiply(agreedPrice).setScale(2, RoundingMode.HALF_UP);
        Instant now = Instant.now();

        Order order = new Order();
        order.setBuyer(offer.getBuyer());
        order.setRequirement(offer.getRequirement());
        order.setSourceOfferId(offer.getId());
        order.setOrderNumber("KN-" + LocalDate.now(IST).getYear() + "-"
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        order.setSubtotal(lineTotal);
        order.setLogisticsFee(BigDecimal.ZERO);
        order.setTotalAmount(lineTotal);
        order.setCurrency(offer.getCurrency());
        order.setStatus(OrderStatus.CONFIRMED);
        String deliveryAddr = offer.getBuyer().getDeliveryLocation() != null
                ? offer.getBuyer().getDeliveryLocation()
                : (offer.getBuyer().getRegisteredLocation() != null
                ? offer.getBuyer().getRegisteredLocation()
                : "Buyer registered location");
        order.setDeliveryAddressSnapshot(deliveryAddr);
        order.setDeliveryTerms(offer.getDeliveryTerms());
        order.setPaymentTerms("Pending settlement in Stage 8");
        order.setPaymentStatus("PENDING");
        order.setExpectedPickupOrDeliveryDate(
                offer.getRequirement() != null && offer.getRequirement().getRequiredBy() != null
                        ? offer.getRequirement().getRequiredBy()
                        : LocalDate.now(IST).plusDays(3));
        order.setPlacedAt(now);
        order.setConfirmedAt(now);
        order = orderRepository.save(order);

        OrderItem item = new OrderItem();
        item.setOrder(order);
        item.setProduct(reservedSupply.getProduct());
        item.setSupplyListing(reservedSupply);
        item.setProductNameSnapshot(reservedSupply.getProduct().getName());
        item.setQualityGradeSnapshot(reservedSupply.getQuality());
        item.setQuantity(agreedQty);
        item.setUnit(agreedUnit);
        item.setUnitPrice(agreedPrice);
        item.setLineTotal(lineTotal);
        orderItemRepository.save(item);
        order.getItems().add(item);

        OrderStatusHistory pendingHist = new OrderStatusHistory();
        pendingHist.setOrder(order);
        pendingHist.setPreviousStatus(null);
        pendingHist.setNewStatus(OrderStatus.PENDING);
        pendingHist.setChangedByUser(actorUser);
        pendingHist.setNote("Order initiated from accepted offer #" + offer.getId());
        statusHistoryRepository.save(pendingHist);

        OrderStatusHistory confHist = new OrderStatusHistory();
        confHist.setOrder(order);
        confHist.setPreviousStatus(OrderStatus.PENDING);
        confHist.setNewStatus(OrderStatus.CONFIRMED);
        confHist.setChangedByUser(actorUser);
        confHist.setNote("Order confirmed with " + agreedQty.stripTrailingZeros().toPlainString()
                + " " + agreedUnit + " @ ₹" + agreedPrice + "/" + agreedUnit);
        statusHistoryRepository.save(confHist);

        OrderPreparation prep = new OrderPreparation();
        prep.setOrder(order);
        prep.setFarmer(offer.getFarmer());
        prep.setPreparedQuantity(BigDecimal.ZERO);
        prep.setUnit(agreedUnit);
        prep.setQualityGradeConfirmed(reservedSupply.getQuality());
        prep.setPreparationStatus(PreparationStatus.NOT_STARTED);
        preparationRepository.save(prep);

        Shipment shipment = new Shipment();
        shipment.setOrder(order);
        shipment.setOrigin(offer.getPickupLocation() != null
                ? offer.getPickupLocation()
                : (reservedSupply.getLocation() != null ? reservedSupply.getLocation() : "Farmer location"));
        shipment.setDestination(deliveryAddr);
        shipment.setShipmentStatus(ShipmentStatus.PLANNED);
        shipment.setTrackingReference("TRK-" + order.getOrderNumber());
        shipment = shipmentRepository.save(shipment);

        ShipmentEvent shipEvent = new ShipmentEvent();
        shipEvent.setShipment(shipment);
        shipEvent.setEventType(ShipmentEventType.CREATED);
        shipEvent.setLocationText(shipment.getOrigin());
        shipEvent.setDescription("Shipment planned for confirmed order " + order.getOrderNumber());
        shipEvent.setCreatedByUser(actorUser);
        shipmentEventRepository.save(shipEvent);

        offer.setCreatedOrderId(order.getId());
        offer.setStatus(OfferStatus.CONVERTED_TO_ORDER);
        offer = buyerOfferRepository.save(offer);

        OfferHistory hist = new OfferHistory();
        hist.setOffer(offer);
        hist.setActorUser(actorUser);
        hist.setActorRole("SYSTEM");
        hist.setEventType(OfferEventType.ORDER_CREATED);
        hist.setProposedPricePerUnit(agreedPrice);
        hist.setProposedQuantity(agreedQty);
        hist.setUnit(agreedUnit);
        hist.setMessage("Confirmed order " + order.getOrderNumber() + " created");
        offerHistoryRepository.save(hist);

        notifyUser(offer.getFarmer().getRoleAccount().getUser(), "ORDER_CONFIRMED",
                "Order " + order.getOrderNumber() + " confirmed",
                reservedSupply.getProduct().getName() + " · " + agreedQty + " " + agreedUnit + " confirmed.",
                order.getId());
        notifyUser(offer.getBuyer().getRoleAccount().getUser(), "ORDER_CONFIRMED",
                "Order " + order.getOrderNumber() + " confirmed",
                reservedSupply.getProduct().getName() + " · " + agreedQty + " " + agreedUnit + " confirmed.",
                order.getId());

        AuditLog audit = new AuditLog();
        audit.setActorUser(actorUser);
        audit.setAction("ORDER_CONFIRMED_FROM_OFFER");
        audit.setEntityType("ORDER");
        audit.setEntityId(order.getId());
        audit.setMetadataJson("{\"offerId\":" + offer.getId() + ",\"orderNumber\":\"" + order.getOrderNumber() + "\"}");
        auditLogRepository.save(audit);

        if (offer.getRequirement() != null) {
            requirementFulfillmentService.syncRequirementFulfillment(offer.getRequirement().getId());
        }

        // Touch UnitConverter check for clarity on reserved quantity unit
        UnitConverter.areCompatible(agreedUnit, reservedSupply.getUnit());

        return order;
    }

    private void notifyUser(User user, String type, String title, String body, Long orderId) {
        Notification n = new Notification();
        n.setUser(user);
        n.setChannel(NotificationChannel.IN_APP);
        n.setNotificationType(type);
        n.setTitle(title);
        n.setBody(body);
        n.setPayloadJson("{\"orderId\":" + orderId + "}");
        n.setDeliveryStatus(NotificationDeliveryStatus.SENT);
        notificationRepository.save(n);
    }
}
