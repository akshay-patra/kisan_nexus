package com.kisannexus.logistics;

import com.kisannexus.audit.AuditLog;
import com.kisannexus.audit.AuditLogRepository;
import com.kisannexus.buyers.Buyer;
import com.kisannexus.authorization.DomainIdentityResolver;
import com.kisannexus.common.enums.NotificationChannel;
import com.kisannexus.common.enums.NotificationDeliveryStatus;
import com.kisannexus.common.enums.OrderQualityInspectionResult;
import com.kisannexus.common.enums.OrderStatus;
import com.kisannexus.common.storage.PrivateStorageService;
import com.kisannexus.common.enums.QualityGrade;
import com.kisannexus.orders.Order;
import com.kisannexus.orders.OrderItem;
import com.kisannexus.orders.OrderRepository;
import com.kisannexus.notifications.Notification;
import com.kisannexus.notifications.NotificationRepository;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

@Service
public class BuyerReceiptService {

    private final DomainIdentityResolver identityResolver;
    private final OrderRepository orderRepository;
    private final OrderQuantityVerificationRepository quantityRepository;
    private final OrderQualityInspectionRepository inspectionRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final NotificationRepository notificationRepository;
    private final PrivateStorageService storageService;

    public BuyerReceiptService(
            DomainIdentityResolver identityResolver,
            OrderRepository orderRepository,
            OrderQuantityVerificationRepository quantityRepository,
            OrderQualityInspectionRepository inspectionRepository,
            UserRepository userRepository,
            AuditLogRepository auditLogRepository,
            NotificationRepository notificationRepository,
            PrivateStorageService storageService
    ) {
        this.identityResolver = identityResolver;
        this.orderRepository = orderRepository;
        this.quantityRepository = quantityRepository;
        this.inspectionRepository = inspectionRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.notificationRepository = notificationRepository;
        this.storageService = storageService;
    }

    public record QuantityVerificationRequest(
            @NotNull Long orderItemId,
            @NotNull @DecimalMin("0.000") BigDecimal receivedQuantity,
            @NotNull @DecimalMin("0.000") BigDecimal acceptedQuantity,
            @NotNull @DecimalMin("0.000") BigDecimal rejectedQuantity,
            @DecimalMin("0.000") BigDecimal dispatchedQuantity,
            @Size(max = 1000) String notes
    ) {
    }

    public record QualityInspectionRequest(
            @NotNull Long orderItemId,
            @NotNull OrderQualityInspectionResult result,
            QualityGrade observedGrade,
            @Size(max = 160) String visualCondition,
            @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal moisturePercent,
            @Size(max = 160) String packagingCondition,
            @Size(max = 1000) String notes
    ) {
    }

    public record QuantityVerificationDto(
            Long id,
            Long orderItemId,
            String productName,
            BigDecimal orderedQuantity,
            BigDecimal dispatchedQuantity,
            BigDecimal receivedQuantity,
            BigDecimal acceptedQuantity,
            BigDecimal rejectedQuantity,
            String unit,
            String notes,
            String verifiedBy,
            String source,
            boolean hasEvidence,
            Instant verifiedAt
    ) {
    }

    public record QualityInspectionDto(
            Long id,
            Long orderItemId,
            String productName,
            String expectedGrade,
            String observedGrade,
            OrderQualityInspectionResult result,
            String visualCondition,
            BigDecimal moisturePercent,
            String packagingCondition,
            String notes,
            String inspectedBy,
            String source,
            boolean hasEvidence,
            Instant inspectedAt
    ) {
    }

    public record ReceiptRecordsDto(
            List<QuantityVerificationDto> quantityVerifications,
            List<QualityInspectionDto> qualityInspections
    ) {
    }

    public record EvidenceContent(byte[] bytes, String contentType) {
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('order:read:own') and @orderGuard.canAccess(#orderId, principal)")
    public ReceiptRecordsDto getReceiptRecords(AuthenticatedPrincipal principal, Long orderId) {
        return new ReceiptRecordsDto(
                quantityRepository.findByOrderItemOrderIdOrderByVerifiedAtDesc(orderId).stream()
                        .map(this::toQuantityDto).toList(),
                inspectionRepository.findByOrderItemOrderIdOrderByInspectedAtDesc(orderId).stream()
                        .map(this::toInspectionDto).toList()
        );
    }

    @Transactional
    @PreAuthorize("hasRole('BUYER')")
    public QuantityVerificationDto recordQuantityVerification(
            AuthenticatedPrincipal principal,
            Long orderId,
            QuantityVerificationRequest request,
            MultipartFile evidence
    ) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        Order order = orderRepository.findByIdAndBuyerRoleAccountId(orderId, buyer.getRoleAccount().getId())
                .orElseThrow(() -> new AccessDeniedException("Order is not accessible to this buyer"));
        requireReceiptEligibleStatus(order);
        OrderItem item = requireOrderItem(order, request.orderItemId());
        requireQuantityTotals(request);

        User actor = userRepository.findById(principal.userId())
                .orElseThrow(() -> new IllegalStateException("Authenticated user not found"));
        OrderQuantityVerification verification = new OrderQuantityVerification();
        verification.setOrderItem(item);
        verification.setVerifiedByUser(actor);
        verification.setOrderedQuantitySnapshot(item.getQuantity());
        verification.setReceivedQuantity(request.receivedQuantity());
        verification.setDispatchedQuantity(request.dispatchedQuantity());
        verification.setAcceptedQuantity(request.acceptedQuantity());
        verification.setRejectedQuantity(request.rejectedQuantity());
        verification.setUnit(item.getUnit());
        verification.setNotes(clean(request.notes()));
        attachEvidence(evidence, "order-quantity-verifications", verification::setEvidenceStorageKey,
                verification::setEvidenceContentType);
        verification = quantityRepository.save(verification);

        audit(actor, "ORDER_QUANTITY_VERIFIED", "ORDER", orderId);
        notifySupplier(item, order, "ORDER_QUANTITY_VERIFIED", "Buyer recorded received quantity",
                item.getProductNameSnapshot() + ": " + request.receivedQuantity() + " " + item.getUnit());
        return toQuantityDto(verification);
    }

    @Transactional
    @PreAuthorize("hasRole('BUYER')")
    public QualityInspectionDto recordQualityInspection(
            AuthenticatedPrincipal principal,
            Long orderId,
            QualityInspectionRequest request,
            MultipartFile evidence
    ) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        Order order = orderRepository.findByIdAndBuyerRoleAccountId(orderId, buyer.getRoleAccount().getId())
                .orElseThrow(() -> new AccessDeniedException("Order is not accessible to this buyer"));
        requireReceiptEligibleStatus(order);
        OrderItem item = requireOrderItem(order, request.orderItemId());
        User actor = userRepository.findById(principal.userId())
                .orElseThrow(() -> new IllegalStateException("Authenticated user not found"));

        OrderQualityInspection inspection = new OrderQualityInspection();
        inspection.setOrderItem(item);
        inspection.setInspectedByUser(actor);
        inspection.setInspectorRole("BUYER");
        inspection.setResult(request.result());
        inspection.setExpectedGrade(item.getQualityGradeSnapshot());
        inspection.setObservedGrade(request.observedGrade());
        inspection.setVisualCondition(clean(request.visualCondition()));
        inspection.setMoisturePercent(request.moisturePercent());
        inspection.setPackagingCondition(clean(request.packagingCondition()));
        inspection.setNotes(clean(request.notes()));
        attachEvidence(evidence, "order-quality-inspections", inspection::setEvidenceStorageKey,
                inspection::setEvidenceContentType);
        inspection = inspectionRepository.save(inspection);

        audit(actor, "ORDER_QUALITY_OBSERVATION_RECORDED", "ORDER", orderId);
        notifySupplier(item, order, "ORDER_QUALITY_OBSERVATION_RECORDED", "Buyer recorded a receipt observation",
                item.getProductNameSnapshot() + ": " + request.result().name().replace('_', ' '));
        return toInspectionDto(inspection);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('order:read:own') and @orderGuard.canAccess(#orderId, principal)")
    public EvidenceContent loadQuantityEvidence(
            AuthenticatedPrincipal principal,
            Long orderId,
            Long verificationId
    ) {
        OrderQuantityVerification verification = quantityRepository.findByIdAndOrderItemOrderId(verificationId, orderId)
                .orElseThrow(() -> new IllegalArgumentException("Quantity verification evidence not found"));
        if (verification.getEvidenceStorageKey() == null) {
            throw new IllegalArgumentException("No evidence is attached to this verification");
        }
        return new EvidenceContent(storageService.loadFileBytes(verification.getEvidenceStorageKey()),
                verification.getEvidenceContentType());
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('order:read:own') and @orderGuard.canAccess(#orderId, principal)")
    public EvidenceContent loadInspectionEvidence(
            AuthenticatedPrincipal principal,
            Long orderId,
            Long inspectionId
    ) {
        OrderQualityInspection inspection = inspectionRepository.findByIdAndOrderItemOrderId(inspectionId, orderId)
                .orElseThrow(() -> new IllegalArgumentException("Inspection evidence not found"));
        if (inspection.getEvidenceStorageKey() == null) {
            throw new IllegalArgumentException("No evidence is attached to this inspection");
        }
        return new EvidenceContent(storageService.loadFileBytes(inspection.getEvidenceStorageKey()),
                inspection.getEvidenceContentType());
    }

    private OrderItem requireOrderItem(Order order, Long orderItemId) {
        return order.getItems().stream()
                .filter(item -> Objects.equals(item.getId(), orderItemId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Order item does not belong to this order"));
    }

    private void requireQuantityTotals(QuantityVerificationRequest request) {
        BigDecimal sum = request.acceptedQuantity().add(request.rejectedQuantity());
        if (sum.compareTo(request.receivedQuantity()) != 0) {
            throw new IllegalArgumentException("Accepted and rejected quantities must add up to received quantity");
        }
        if (request.dispatchedQuantity() != null && request.dispatchedQuantity().signum() < 0) {
            throw new IllegalArgumentException("Dispatched quantity cannot be negative");
        }
    }

    private void requireReceiptEligibleStatus(Order order) {
        if (!List.of(OrderStatus.IN_TRANSIT, OrderStatus.DELIVERED, OrderStatus.COMPLETED,
                OrderStatus.DISPUTED, OrderStatus.DELIVERY_FAILED).contains(order.getStatus())) {
            throw new IllegalStateException("Receipt observations can only be recorded after dispatch");
        }
    }

    private void attachEvidence(
            MultipartFile evidence,
            String directory,
            java.util.function.Consumer<String> keySetter,
            java.util.function.Consumer<String> contentTypeSetter
    ) {
        if (evidence != null && !evidence.isEmpty()) {
            PrivateStorageService.StoredHashedFileResult stored = storageService.storeHashedImage(evidence, directory);
            keySetter.accept(stored.storageKey());
            contentTypeSetter.accept(stored.contentType());
        }
    }

    private QuantityVerificationDto toQuantityDto(OrderQuantityVerification verification) {
        OrderItem item = verification.getOrderItem();
        return new QuantityVerificationDto(
                verification.getId(), item.getId(), item.getProductNameSnapshot(),
                verification.getOrderedQuantitySnapshot(), verification.getDispatchedQuantity(), verification.getReceivedQuantity(),
                verification.getAcceptedQuantity(), verification.getRejectedQuantity(),
                verification.getUnit().name(), verification.getNotes(),
                verification.getVerifiedByUser().getFullName(), "BUYER_REPORTED",
                verification.getEvidenceStorageKey() != null, verification.getVerifiedAt()
        );
    }

    private QualityInspectionDto toInspectionDto(OrderQualityInspection inspection) {
        OrderItem item = inspection.getOrderItem();
        return new QualityInspectionDto(
                inspection.getId(), item.getId(), item.getProductNameSnapshot(),
                inspection.getExpectedGrade() != null ? inspection.getExpectedGrade().name() : null,
                inspection.getObservedGrade() != null ? inspection.getObservedGrade().name() : null,
                inspection.getResult(), inspection.getVisualCondition(), inspection.getMoisturePercent(),
                inspection.getPackagingCondition(), inspection.getNotes(),
                inspection.getInspectedByUser().getFullName(), "BUYER_REPORTED",
                inspection.getEvidenceStorageKey() != null, inspection.getInspectedAt()
        );
    }

    private void notifySupplier(OrderItem item, Order order, String type, String title, String body) {
        if (item.getSupplyListing() == null) return;
        User recipient = item.getSupplyListing().getFarmer().getRoleAccount().getUser();
        Notification notification = new Notification();
        notification.setUser(recipient);
        notification.setChannel(NotificationChannel.IN_APP);
        notification.setNotificationType(type);
        notification.setCategory("ORDERS");
        notification.setTitle(title);
        notification.setBody(body);
        notification.setRelatedRoute("/farmer/orders/" + order.getId());
        notification.setPayloadJson("{\"orderId\":" + order.getId() + "}");
        notification.setDeliveryStatus(NotificationDeliveryStatus.SENT);
        notificationRepository.save(notification);
    }

    private void audit(User actor, String action, String entityType, Long entityId) {
        AuditLog log = new AuditLog();
        log.setActorUser(actor);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        auditLogRepository.save(log);
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
