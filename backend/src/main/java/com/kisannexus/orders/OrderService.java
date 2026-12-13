package com.kisannexus.orders;

import com.kisannexus.audit.AuditLog;
import com.kisannexus.audit.AuditLogRepository;
import com.kisannexus.authorization.DomainIdentityResolver;
import com.kisannexus.buyers.Buyer;
import com.kisannexus.buyers.BuyerRepository;
import com.kisannexus.common.enums.MembershipStatus;
import com.kisannexus.common.enums.OrderStatus;
import com.kisannexus.common.enums.QualityGrade;
import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.common.enums.UserRole;
import com.kisannexus.requirements.BuyerRequirement;
import com.kisannexus.requirements.RequirementRepository;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.supply.SupplyListing;
import com.kisannexus.supply.SupplyReservationService;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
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
 * Manages order creation with immutable snapshots, stock reservation, validated status history,
 * strict ownership enforcement, and role-scoped visibility/state transitions.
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

    private static final Set<OrderStatus> BUYER_ALLOWED_TARGETS = Set.of(OrderStatus.CANCELLED);
    private static final Set<OrderStatus> FARMER_ALLOWED_TARGETS = Set.of(
            OrderStatus.CONFIRMED, OrderStatus.DISPATCHED, OrderStatus.DELIVERED
    );
    private static final Set<OrderStatus> FPO_ALLOWED_TARGETS = Set.of(
            OrderStatus.CONFIRMED, OrderStatus.AGGREGATING, OrderStatus.DISPATCHED, OrderStatus.DELIVERED
    );

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final BuyerRepository buyerRepository;
    private final RequirementRepository requirementRepository;
    private final UserRepository userRepository;
    private final SupplyReservationService supplyReservationService;
    private final DomainIdentityResolver domainIdentityResolver;
    private final AuditLogRepository auditLogRepository;

    public OrderService(
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            OrderStatusHistoryRepository historyRepository,
            BuyerRepository buyerRepository,
            RequirementRepository requirementRepository,
            UserRepository userRepository,
            SupplyReservationService supplyReservationService,
            DomainIdentityResolver domainIdentityResolver,
            AuditLogRepository auditLogRepository
    ) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.historyRepository = historyRepository;
        this.buyerRepository = buyerRepository;
        this.requirementRepository = requirementRepository;
        this.userRepository = userRepository;
        this.supplyReservationService = supplyReservationService;
        this.domainIdentityResolver = domainIdentityResolver;
        this.auditLogRepository = auditLogRepository;
    }

    public record SupplyLineRequest(
            @NotNull Long supplyListingId,
            @NotNull BigDecimal quantity,
            @NotNull QuantityUnit unit,
            BigDecimal agreedUnitPrice
    ) {
    }

    public record PlaceOrderRequest(
            Long requirementId,
            @NotBlank String deliveryAddressSnapshot,
            BigDecimal logisticsFee,
            @NotEmpty @Valid List<SupplyLineRequest> lines
    ) {
    }

    public record OrderStatusTransitionRequest(
            @NotNull OrderStatus nextStatus,
            String note
    ) {
    }

    public record OrderItemResponse(
            Long id,
            Long productId,
            String productNameSnapshot,
            QualityGrade qualityGradeSnapshot,
            Long supplyListingId,
            Long aggregationId,
            BigDecimal quantity,
            QuantityUnit unit,
            BigDecimal unitPrice,
            BigDecimal lineTotal
    ) {
    }

    public record OrderResponse(
            Long id,
            String orderNumber,
            Long buyerId,
            OrderStatus status,
            BigDecimal subtotal,
            BigDecimal logisticsFee,
            BigDecimal totalAmount,
            String currency,
            String deliveryAddressSnapshot,
            Instant placedAt,
            List<OrderItemResponse> items
    ) {
    }

    @Transactional
    @PreAuthorize("hasAuthority('order:create')")
    public OrderResponse placeOrder(AuthenticatedPrincipal principal, PlaceOrderRequest request) {
        Buyer buyer = domainIdentityResolver.requireActiveBuyer(principal);
        BuyerRequirement requirement = null;
        if (request.requirementId() != null) {
            requirement = requirementRepository.findByIdAndBuyerRoleAccountId(
                            request.requirementId(), principal.roleAccountId())
                    .orElseThrow(() -> new AccessDeniedException("Buyer requirement is not accessible"));
        }
        Order order = createOrderInternal(
                buyer,
                requirement,
                request.deliveryAddressSnapshot(),
                request.logisticsFee(),
                request.lines(),
                principal.userId()
        );
        return toBuyerOrAdminResponse(order, order.getItems());
    }

    @Transactional
    @PreAuthorize("hasAuthority('order:create')")
    public Order placeDirectSupplyOrder(
            Long buyerId,
            Long requirementId,
            String deliveryAddressSnapshot,
            BigDecimal logisticsFee,
            List<SupplyLineRequest> lines,
            Long actorUserId
    ) {
        AuthenticatedPrincipal principal = requireAuthenticatedPrincipal();
        Buyer buyer;
        BuyerRequirement requirement = null;
        if (UserRole.ADMIN.name().equals(principal.activeRole())) {
            buyer = buyerRepository.findById(buyerId)
                    .orElseThrow(() -> new IllegalArgumentException("Buyer not found"));
            if (requirementId != null) {
                requirement = requirementRepository.findById(requirementId)
                        .orElseThrow(() -> new IllegalArgumentException("Buyer requirement not found"));
            }
        } else {
            buyer = domainIdentityResolver.requireActiveBuyer(principal);
            if (buyerId != null && !buyer.getId().equals(buyerId)) {
                throw new AccessDeniedException("Cannot place order for another buyer account");
            }
            if (requirementId != null) {
                requirement = requirementRepository.findByIdAndBuyerRoleAccountId(
                                requirementId, principal.roleAccountId())
                        .orElseThrow(() -> new AccessDeniedException("Buyer requirement is not owned by authenticated buyer"));
            }
        }

        return createOrderInternal(
                buyer,
                requirement,
                deliveryAddressSnapshot,
                logisticsFee,
                lines,
                principal.userId()
        );
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('order:read:own') or hasAuthority('admin:orders:read')")
    public OrderResponse getOrderForPrincipal(Long orderId, AuthenticatedPrincipal principal) {
        if (principal == null || principal.activeRole() == null) {
            throw new AccessDeniedException("Authenticated role session is required");
        }
        String role = principal.activeRole();
        if (UserRole.ADMIN.name().equals(role)) {
            Order order = orderRepository.findById(orderId)
                    .orElseThrow(() -> new IllegalArgumentException("Order not found"));
            return toBuyerOrAdminResponse(order, order.getItems());
        }
        if (UserRole.BUYER.name().equals(role)) {
            domainIdentityResolver.requireActiveBuyer(principal);
            Order order = orderRepository.findByIdAndBuyerRoleAccountId(orderId, principal.roleAccountId())
                    .orElseThrow(() -> new AccessDeniedException("Order is not accessible"));
            return toBuyerOrAdminResponse(order, order.getItems());
        }
        if (UserRole.FARMER.name().equals(role)) {
            domainIdentityResolver.requireActiveFarmer(principal);
            List<OrderItem> ownItems = orderItemRepository.findByOrderIdAndSupplyListingFarmerRoleAccountId(
                    orderId, principal.roleAccountId());
            if (ownItems.isEmpty()) {
                throw new AccessDeniedException("Order is not accessible to authenticated farmer");
            }
            Order order = ownItems.get(0).getOrder();
            return toParticipantRedactedResponse(order, ownItems);
        }
        if (UserRole.FPO.name().equals(role)) {
            List<OrderItem> fpoItems = orderItemRepository.findByOrderIdAndFpoMemberRoleAccountId(
                    orderId, principal.roleAccountId(), MembershipStatus.ACTIVE);
            if (fpoItems.isEmpty()) {
                throw new AccessDeniedException("Order is not accessible to authenticated FPO");
            }
            Order order = fpoItems.get(0).getOrder();
            return toParticipantRedactedResponse(order, fpoItems);
        }
        throw new AccessDeniedException("Role cannot read order details");
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('order:read:own')")
    public List<OrderResponse> listMyOrders(AuthenticatedPrincipal principal) {
        if (principal == null || principal.activeRole() == null) {
            throw new AccessDeniedException("Authenticated role session is required");
        }
        String role = principal.activeRole();
        if (UserRole.BUYER.name().equals(role)) {
            domainIdentityResolver.requireActiveBuyer(principal);
            return orderRepository.findByBuyerRoleAccountId(principal.roleAccountId()).stream()
                    .map(o -> toBuyerOrAdminResponse(o, o.getItems()))
                    .toList();
        }
        if (UserRole.FARMER.name().equals(role)) {
            domainIdentityResolver.requireActiveFarmer(principal);
            return orderRepository.findDistinctByFarmerRoleAccountId(principal.roleAccountId()).stream()
                    .map(o -> {
                        List<OrderItem> ownItems = orderItemRepository.findByOrderIdAndSupplyListingFarmerRoleAccountId(
                                o.getId(), principal.roleAccountId());
                        return toParticipantRedactedResponse(o, ownItems);
                    })
                    .toList();
        }
        if (UserRole.FPO.name().equals(role)) {
            return orderRepository.findDistinctByFpoMemberRoleAccountId(
                            principal.roleAccountId(), MembershipStatus.ACTIVE).stream()
                    .map(o -> {
                        List<OrderItem> fpoItems = orderItemRepository.findByOrderIdAndFpoMemberRoleAccountId(
                                o.getId(), principal.roleAccountId(), MembershipStatus.ACTIVE);
                        return toParticipantRedactedResponse(o, fpoItems);
                    })
                    .toList();
        }
        throw new AccessDeniedException("Role does not own personal orders");
    }

    @Transactional
    @PreAuthorize("(hasAnyAuthority('order:cancel:own', 'order:status:farmer', 'order:status:fpo') and @orderGuard.canAccess(#orderId, principal)) or hasAuthority('admin:orders:manage')")
    public OrderResponse transitionStatus(
            Long orderId,
            OrderStatus nextStatus,
            String note,
            AuthenticatedPrincipal principal
    ) {
        Order updated = transitionStatusInternal(orderId, nextStatus, principal, note);
        return getOrderForPrincipal(updated.getId(), principal);
    }

    @Transactional
    @PreAuthorize("(hasAnyAuthority('order:cancel:own', 'order:status:farmer', 'order:status:fpo') and @orderGuard.canAccess(#orderId, authentication.principal)) or hasAuthority('admin:orders:manage')")
    public Order transitionStatus(Long orderId, OrderStatus nextStatus, Long actorUserId, String note) {
        AuthenticatedPrincipal principal = requireAuthenticatedPrincipal();
        return transitionStatusInternal(orderId, nextStatus, principal, note);
    }

    private Order createOrderInternal(
            Buyer buyer,
            BuyerRequirement requirement,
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

    private Order transitionStatusInternal(
            Long orderId,
            OrderStatus nextStatus,
            AuthenticatedPrincipal principal,
            String note
    ) {
        if (nextStatus == null) {
            throw new IllegalArgumentException("Target order status is required");
        }
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));

        enforceRoleTransitionPermission(order, nextStatus, principal);

        OrderStatus current = order.getStatus();
        Set<OrderStatus> allowed = ALLOWED_TRANSITIONS.getOrDefault(current, Set.of());
        if (!allowed.contains(nextStatus)) {
            throw new IllegalStateException("Invalid order status transition from " + current + " to " + nextStatus);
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
        if (nextStatus == OrderStatus.CONFIRMED) {
            order.setConfirmedAt(now);
        } else if (nextStatus == OrderStatus.DELIVERED) {
            order.setDeliveredAt(now);
        } else if (nextStatus == OrderStatus.CANCELLED) {
            order.setCancelledAt(now);
        }
        order = orderRepository.save(order);

        recordHistory(order, current, nextStatus, principal.userId(), note);

        if (UserRole.ADMIN.name().equals(principal.activeRole())) {
            AuditLog auditLog = new AuditLog();
            userRepository.findById(principal.userId()).ifPresent(auditLog::setActorUser);
            auditLog.setAction("ADMIN_ORDER_STATUS_OVERRIDE");
            auditLog.setEntityType("ORDER");
            auditLog.setEntityId(order.getId());
            auditLog.setMetadataJson("{\"from\":\"" + current + "\",\"to\":\"" + nextStatus + "\"}");
            auditLogRepository.save(auditLog);
        }

        return order;
    }

    private void enforceRoleTransitionPermission(
            Order order,
            OrderStatus nextStatus,
            AuthenticatedPrincipal principal
    ) {
        String role = principal.activeRole();
        if (UserRole.ADMIN.name().equals(role)) {
            return;
        }
        if (UserRole.BUYER.name().equals(role)) {
            if (!order.getBuyer().getRoleAccount().getId().equals(principal.roleAccountId())
                    || !BUYER_ALLOWED_TARGETS.contains(nextStatus)) {
                throw new AccessDeniedException("Buyer is not authorized for order status transition to " + nextStatus);
            }
            return;
        }
        if (UserRole.FARMER.name().equals(role)) {
            boolean ownsItem = orderItemRepository.existsByOrderIdAndSupplyListingFarmerRoleAccountId(
                    order.getId(), principal.roleAccountId());
            if (!ownsItem || !FARMER_ALLOWED_TARGETS.contains(nextStatus)) {
                throw new AccessDeniedException("Farmer is not authorized for order status transition to " + nextStatus);
            }
            return;
        }
        if (UserRole.FPO.name().equals(role)) {
            boolean fpoParticipant = orderItemRepository.existsFpoOrderAccess(
                    order.getId(), principal.roleAccountId(), MembershipStatus.ACTIVE);
            if (!fpoParticipant || !FPO_ALLOWED_TARGETS.contains(nextStatus)) {
                throw new AccessDeniedException("FPO is not authorized for order status transition to " + nextStatus);
            }
            return;
        }
        throw new AccessDeniedException("Unauthorized role for order status transition");
    }

    private AuthenticatedPrincipal requireAuthenticatedPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedPrincipal p) {
            return p;
        }
        throw new AccessDeniedException("Authenticated principal is required");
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

    private OrderResponse toBuyerOrAdminResponse(Order order, List<OrderItem> items) {
        return new OrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getBuyer().getId(),
                order.getStatus(),
                order.getSubtotal(),
                order.getLogisticsFee(),
                order.getTotalAmount(),
                order.getCurrency(),
                order.getDeliveryAddressSnapshot(),
                order.getPlacedAt(),
                items.stream().map(this::toItemResponse).toList()
        );
    }

    private OrderResponse toParticipantRedactedResponse(Order order, List<OrderItem> scopedItems) {
        BigDecimal scopedSubtotal = BigDecimal.ZERO;
        for (OrderItem item : scopedItems) {
            if (item.getLineTotal() != null) {
                scopedSubtotal = scopedSubtotal.add(item.getLineTotal());
            }
        }
        return new OrderResponse(
                order.getId(),
                order.getOrderNumber(),
                null,
                order.getStatus(),
                scopedSubtotal,
                null,
                scopedSubtotal,
                order.getCurrency(),
                null,
                order.getPlacedAt(),
                scopedItems.stream().map(this::toItemResponse).toList()
        );
    }

    private OrderItemResponse toItemResponse(OrderItem item) {
        return new OrderItemResponse(
                item.getId(),
                item.getProduct().getId(),
                item.getProductNameSnapshot(),
                item.getQualityGradeSnapshot(),
                item.getSupplyListing() != null ? item.getSupplyListing().getId() : null,
                item.getAggregation() != null ? item.getAggregation().getId() : null,
                item.getQuantity(),
                item.getUnit(),
                item.getUnitPrice(),
                item.getLineTotal()
        );
    }
}
