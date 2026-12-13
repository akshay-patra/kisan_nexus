package com.kisannexus.finance;

import com.kisannexus.audit.AuditLog;
import com.kisannexus.audit.AuditLogRepository;
import com.kisannexus.buyers.Buyer;
import com.kisannexus.common.enums.*;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.finance.FinanceDtos.*;
import com.kisannexus.notifications.Notification;
import com.kisannexus.notifications.NotificationRepository;
import com.kisannexus.orders.Order;
import com.kisannexus.orders.OrderItem;
import com.kisannexus.orders.OrderRepository;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.authorization.DomainIdentityResolver;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.*;

@Service
public class FinanceService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final DomainIdentityResolver identityResolver;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentWebhookEventRepository webhookEventRepository;
    private final PayoutAccountRepository payoutAccountRepository;
    private final SettlementRepository settlementRepository;
    private final SettlementItemRepository settlementItemRepository;
    private final FinancialTransactionRepository transactionRepository;
    private final InvoiceRepository invoiceRepository;
    private final RefundRepository refundRepository;
    private final FinancialDisputeRepository disputeRepository;
    private final PlatformFeeConfigRepository feeConfigRepository;
    private final NotificationRepository notificationRepository;
    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;
    private final PaymentGatewayProvider gatewayProvider;

    public FinanceService(
            DomainIdentityResolver identityResolver,
            OrderRepository orderRepository,
            PaymentRepository paymentRepository,
            PaymentWebhookEventRepository webhookEventRepository,
            PayoutAccountRepository payoutAccountRepository,
            SettlementRepository settlementRepository,
            SettlementItemRepository settlementItemRepository,
            FinancialTransactionRepository transactionRepository,
            InvoiceRepository invoiceRepository,
            RefundRepository refundRepository,
            FinancialDisputeRepository disputeRepository,
            PlatformFeeConfigRepository feeConfigRepository,
            NotificationRepository notificationRepository,
            AuditLogRepository auditLogRepository,
            UserRepository userRepository,
            PaymentGatewayProvider gatewayProvider) {
        this.identityResolver = identityResolver;
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.webhookEventRepository = webhookEventRepository;
        this.payoutAccountRepository = payoutAccountRepository;
        this.settlementRepository = settlementRepository;
        this.settlementItemRepository = settlementItemRepository;
        this.transactionRepository = transactionRepository;
        this.invoiceRepository = invoiceRepository;
        this.refundRepository = refundRepository;
        this.disputeRepository = disputeRepository;
        this.feeConfigRepository = feeConfigRepository;
        this.notificationRepository = notificationRepository;
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
        this.gatewayProvider = gatewayProvider;
    }

    // -------------------------------------------------------------------------
    // Farmer: Earnings Overview
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('FARMER')")
    public EarningsOverviewDto getFarmerEarningsOverview(AuthenticatedPrincipal principal) {
        Farmer farmer = identityResolver.requireActiveFarmer(principal);
        List<Order> farmerOrders = orderRepository.findByFarmerIdOrderByPlacedAtDesc(farmer.getId());
        List<Payment> payments = paymentRepository.findByFarmerIdOrderByCreatedAtDesc(farmer.getId());
        List<Settlement> settlements = settlementRepository.findByFarmerIdOrderByCreatedAtDesc(farmer.getId());
        List<Refund> refunds = refundRepository.findByFarmerIdOrderByCreatedAtDesc(farmer.getId());
        List<FinancialTransaction> txs = transactionRepository.findByFarmerIdOrderByCreatedAtDesc(farmer.getId());
        PlatformFeeConfig feeCfg = readDefaultFeeConfig();

        BigDecimal totalOrderValue = BigDecimal.ZERO;
        BigDecimal grossEarnings = BigDecimal.ZERO;
        Map<String, BigDecimal> monthTotals = new TreeMap<>();
        Map<String, Integer> monthCounts = new HashMap<>();
        Map<String, BigDecimal> cropTotals = new LinkedHashMap<>();
        Map<String, Integer> cropCounts = new HashMap<>();

        for (Order o : farmerOrders) {
            if (o.getStatus() == OrderStatus.CANCELLED || o.getStatus() == OrderStatus.DELIVERY_FAILED) {
                continue;
            }
            BigDecimal amount = o.getTotalAmount() != null ? o.getTotalAmount() : BigDecimal.ZERO;
            totalOrderValue = totalOrderValue.add(amount);
            if (o.getStatus() == OrderStatus.DELIVERED || o.getStatus() == OrderStatus.COMPLETED) {
                grossEarnings = grossEarnings.add(amount);
                String ym = YearMonth.from(o.getPlacedAt().atZone(IST)).toString();
                monthTotals.merge(ym, amount, (a, b) -> a.add(b));
                monthCounts.merge(ym, 1, (a, b) -> a + b);
            }
            for (OrderItem item : o.getItems()) {
                String crop = item.getProduct() != null ? item.getProduct().getName() : "Produce";
                BigDecimal line = item.getLineTotal() != null ? item.getLineTotal() : BigDecimal.ZERO;
                cropTotals.merge(crop, line, (a, b) -> a.add(b));
                cropCounts.merge(crop, 1, (a, b) -> a + b);
            }
        }

        BigDecimal paymentsReceived = BigDecimal.ZERO;
        BigDecimal pendingPayments = BigDecimal.ZERO;
        Map<String, Integer> statusDist = new LinkedHashMap<>();
        for (Payment p : payments) {
            statusDist.merge(p.getStatus().name(), 1, (a, b) -> a + b);
            if (p.getStatus() == PaymentStatus.SUCCESSFUL
                    || p.getStatus() == PaymentStatus.PARTIALLY_REFUNDED) {
                paymentsReceived = paymentsReceived.add(p.getPaymentAmount().subtract(p.getRefundedAmount()));
            } else if (p.getStatus() == PaymentStatus.CREATED
                    || p.getStatus() == PaymentStatus.INITIATED
                    || p.getStatus() == PaymentStatus.PROCESSING) {
                pendingPayments = pendingPayments.add(p.getPaymentAmount());
            }
        }

        BigDecimal settledCompleted = BigDecimal.ZERO;
        BigDecimal settlementInProgress = BigDecimal.ZERO;
        BigDecimal eligibleNotSettled = BigDecimal.ZERO;
        for (Settlement s : settlements) {
            if (s.getStatus() == SettlementStatus.COMPLETED) {
                settledCompleted = settledCompleted.add(s.getNetPayableAmount());
            } else if (s.getStatus() == SettlementStatus.PENDING || s.getStatus() == SettlementStatus.PROCESSING) {
                settlementInProgress = settlementInProgress.add(s.getNetPayableAmount());
            } else if (s.getStatus() == SettlementStatus.ELIGIBLE) {
                eligibleNotSettled = eligibleNotSettled.add(s.getNetPayableAmount());
            }
        }

        BigDecimal refundsTotal = refunds.stream()
                .filter(r -> r.getStatus() == RefundStatus.COMPLETED || r.getStatus() == RefundStatus.APPROVED)
                .map(r -> r.getRefundAmount())
                .reduce(BigDecimal.ZERO, (a, b) -> a.add(b));

        BigDecimal availableForSettlement = eligibleNotSettled.max(
                paymentsReceived.subtract(settledCompleted).subtract(settlementInProgress).max(BigDecimal.ZERO));

        List<EarningsBreakdownPoint> monthlyTrend = monthTotals.entrySet().stream()
                .map(e -> new EarningsBreakdownPoint(e.getKey(), e.getValue(), monthCounts.getOrDefault(e.getKey(), 0)))
                .toList();
        List<EarningsBreakdownPoint> cropBreakdown = cropTotals.entrySet().stream()
                .map(e -> new EarningsBreakdownPoint(e.getKey(), e.getValue(), cropCounts.getOrDefault(e.getKey(), 0)))
                .toList();
        List<FinancialActivityItemDto> recentActivity = txs.stream().limit(10).map(this::toTxDto).toList();

        return new EarningsOverviewDto(
                gatewayStatusDto(),
                totalOrderValue.setScale(2, RoundingMode.HALF_UP),
                grossEarnings.setScale(2, RoundingMode.HALF_UP),
                paymentsReceived.setScale(2, RoundingMode.HALF_UP),
                pendingPayments.setScale(2, RoundingMode.HALF_UP),
                availableForSettlement.setScale(2, RoundingMode.HALF_UP),
                settlementInProgress.setScale(2, RoundingMode.HALF_UP),
                settledCompleted.setScale(2, RoundingMode.HALF_UP),
                refundsTotal.setScale(2, RoundingMode.HALF_UP),
                feeCfg.getPlatformFeePercent(),
                feeCfg.getTaxPercent(),
                "INR",
                monthlyTrend,
                cropBreakdown,
                statusDist,
                recentActivity);
    }

    // -------------------------------------------------------------------------
    // Payments (Farmer view, Buyer initiation, Signed Webhook verification)
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('FARMER')")
    public List<PaymentDto> listFarmerPayments(AuthenticatedPrincipal principal) {
        Farmer farmer = identityResolver.requireActiveFarmer(principal);
        return paymentRepository.findByFarmerIdOrderByCreatedAtDesc(farmer.getId())
                .stream().map(this::toPaymentDto).toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('BUYER')")
    public List<PaymentDto> listBuyerPayments(AuthenticatedPrincipal principal) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        return paymentRepository.findByBuyerIdOrderByCreatedAtDesc(buyer.getId())
                .stream().map(this::toPaymentDto).toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('BUYER')")
    public TransactionPageDto listBuyerTransactions(AuthenticatedPrincipal principal, int page, int size) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        Page<FinancialTransaction> pg = transactionRepository.findByBuyerId(
                buyer.getId(), PageRequest.of(safePage, safeSize, Sort.by(
                        Sort.Order.desc("createdAt"), Sort.Order.desc("id"))));
        return new TransactionPageDto(
                pg.getContent().stream().map(tx -> toTxDto(tx, true)).toList(),
                pg.getNumber(), pg.getSize(), pg.getTotalElements(), pg.getTotalPages());
    }

    /**
     * Initiates a payment strictly from the backend order total (never trusts
     * frontend amount).
     * Idempotent when idempotencyKey is provided.
     */
    @Transactional
    @PreAuthorize("hasRole('BUYER')")
    public PaymentDto initiateBuyerPayment(AuthenticatedPrincipal principal, InitiatePaymentRequest request) {
        if (!gatewayProvider.supportsPaymentInitiation()
                || !gatewayProvider.supportsProviderWebhookVerification()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, gatewayProvider.configurationMessage());
        }
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        Order order = orderRepository.findById(request.orderId())
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        if (!Objects.equals(order.getBuyer().getId(), buyer.getId())) {
            throw new AccessDeniedException("You do not own this order");
        }
        if (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()) {
            Optional<Payment> existing = paymentRepository.findByIdempotencyKey(request.idempotencyKey().trim());
            if (existing.isPresent()) {
                if (!Objects.equals(existing.get().getBuyer().getId(), buyer.getId())
                        || !Objects.equals(existing.get().getOrder().getId(), order.getId())) {
                    throw new IllegalStateException("Idempotency key is already associated with another payment");
                }
                return toPaymentDto(existing.get());
            }
        }

        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new IllegalStateException("Cannot initiate payment for a cancelled order");
        }
        Farmer farmer = resolveOrderFarmer(order);

        Payment p = new Payment();
        p.setPaymentReference("PAY-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase());
        p.setIdempotencyKey(trimToNull(request.idempotencyKey()));
        p.setOrder(order);
        p.setBuyer(buyer);
        p.setFarmer(farmer);
        p.setGrossOrderAmount(order.getTotalAmount());
        p.setPaymentAmount(order.getTotalAmount());
        p.setCurrency(order.getCurrency() != null ? order.getCurrency() : "INR");
        p.setPaymentMethod(trimToNull(request.paymentMethod()));
        p.setGatewayProvider(gatewayProvider.providerName());
        p.setStatus(gatewayProvider.isConfigured() ? PaymentStatus.INITIATED : PaymentStatus.CREATED);
        p.setInitiatedAt(Instant.now());
        if (!gatewayProvider.isConfigured()) {
            p.setFailureReason("LIVE_GATEWAY_NOT_CONFIGURED");
        }
        p = paymentRepository.save(p);

        recordAudit(userRepository.findById(principal.userId()).orElseThrow(),
                "PAYMENT_INITIATED", "PAYMENT", p.getId());
        return toPaymentDto(p);
    }

    /**
     * Signed webhook handler with replay protection and idempotent ledger posting.
     */
    @Transactional
    public PaymentDto processSignedWebhook(String rawPayload, String signatureHeader, PaymentWebhookRequest req) {
        if (!gatewayProvider.supportsProviderWebhookVerification()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, gatewayProvider.configurationMessage());
        }
        if (!gatewayProvider.providerName().equalsIgnoreCase(req.provider().trim())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Webhook provider does not match configured provider");
        }
        if (!Set.of(PaymentStatus.PROCESSING, PaymentStatus.SUCCESSFUL,
                PaymentStatus.FAILED, PaymentStatus.CANCELLED).contains(req.status())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported payment webhook status");
        }
        boolean sigValid = gatewayProvider.verifyWebhookSignature(rawPayload, signatureHeader);
        String sha = sha256Hex(rawPayload != null ? rawPayload : "");

        String provider = req.provider().trim().toUpperCase(Locale.ROOT);
        String eventId = req.eventId().trim();
        Optional<PaymentWebhookEvent> existing = webhookEventRepository.findByProviderAndEventId(provider, eventId);
        if (!sigValid) {
            PaymentWebhookEvent invalidEvent = existing.orElseGet(PaymentWebhookEvent::new);
            invalidEvent.setProvider(provider);
            invalidEvent.setEventId(eventId);
            invalidEvent.setEventType(req.eventType().trim());
            invalidEvent.setPayloadSha256(sha);
            invalidEvent.setSignatureValid(false);
            invalidEvent.setProcessed(false);
            invalidEvent.setProcessingNote("INVALID_WEBHOOK_SIGNATURE");
            webhookEventRepository.save(invalidEvent);
            throw new AccessDeniedException("Invalid webhook signature");
        }

        if (existing.isPresent() && existing.get().isProcessed()) {
            return paymentRepository.findByPaymentReference(req.paymentReference())
                    .map(this::toPaymentDto)
                    .orElseThrow(() -> new IllegalArgumentException("Payment not found"));
        }

        PaymentWebhookEvent ev = existing.orElseGet(PaymentWebhookEvent::new);
        ev.setProvider(provider);
        ev.setEventId(eventId);
        ev.setEventType(req.eventType().trim());
        ev.setPayloadSha256(sha);
        ev.setSignatureValid(true);
        Payment p = paymentRepository.findByPaymentReferenceForUpdate(req.paymentReference())
                .orElseThrow(() -> new IllegalArgumentException("Payment not found"));
        boolean alreadyVerified = p.getVerifiedAt() != null
                || p.getStatus() == PaymentStatus.SUCCESSFUL
                || p.getStatus() == PaymentStatus.PARTIALLY_REFUNDED
                || p.getStatus() == PaymentStatus.REFUNDED;
        if (alreadyVerified && req.status() != PaymentStatus.SUCCESSFUL) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A verified payment cannot be downgraded by a later event");
        }
        boolean newlyVerified = req.status() == PaymentStatus.SUCCESSFUL && !alreadyVerified;

        if (req.gatewayPaymentRef() != null && !req.gatewayPaymentRef().isBlank()) {
            p.setGatewayPaymentRef(req.gatewayPaymentRef().trim());
        }
        if (p.getStatus() != PaymentStatus.PARTIALLY_REFUNDED && p.getStatus() != PaymentStatus.REFUNDED) {
            p.setStatus(req.status());
        }
        p.setFailureReason(trimToNull(req.failureReason()));

        if (req.status() == PaymentStatus.SUCCESSFUL) {
            if (newlyVerified) {
                p.setVerifiedAt(Instant.now());
            }
            Order order = p.getOrder();
            order.setPaymentStatus("PAID");
            orderRepository.save(order);

            if (newlyVerified) {
                postLedgerEntry(order, p, null, p.getFarmer(), p.getBuyer(),
                        FinancialTransactionCategory.BUYER_PAYMENT, EntryDirection.CREDIT,
                        p.getPaymentAmount(), p.getCurrency(),
                        "Verified buyer payment for " + order.getOrderNumber(),
                        p.getGatewayPaymentRef());
                ensureInvoiceForOrder(order, p, "PAYMENT_RECEIPT");
                notifyUser(p.getFarmer().getRoleAccount().getUser(), "PAYMENT_RECEIVED",
                        "Payment received for " + order.getOrderNumber(),
                        "INR " + p.getPaymentAmount() + " verified.");
                notifyUser(p.getBuyer().getRoleAccount().getUser(), "PAYMENT_SUCCESSFUL",
                        "Payment successful for " + order.getOrderNumber(),
                        "Your payment of INR " + p.getPaymentAmount() + " was verified.");
            }
        } else if (req.status() == PaymentStatus.FAILED || req.status() == PaymentStatus.CANCELLED) {
            notifyUser(p.getBuyer().getRoleAccount().getUser(), "PAYMENT_" + req.status().name(),
                    "Payment " + req.status().name().toLowerCase(Locale.ROOT) + " for " + p.getOrder().getOrderNumber(),
                    trimToNull(req.failureReason()) != null ? req.failureReason() : "No funds were confirmed.");
        }
        p = paymentRepository.save(p);

        ev.setProcessed(true);
        ev.setProcessedAt(Instant.now());
        ev.setProcessingNote("OK");
        webhookEventRepository.save(ev);
        return toPaymentDto(p);
    }

    // -------------------------------------------------------------------------
    // Settlements & Payouts
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('FARMER')")
    public SettlementSummaryDto getFarmerSettlements(AuthenticatedPrincipal principal) {
        Farmer farmer = identityResolver.requireActiveFarmer(principal);
        List<Settlement> list = settlementRepository.findByFarmerIdOrderByCreatedAtDesc(farmer.getId());

        BigDecimal eligible = BigDecimal.ZERO;
        BigDecimal awaiting = BigDecimal.ZERO;
        BigDecimal processing = BigDecimal.ZERO;
        BigDecimal completed = BigDecimal.ZERO;
        BigDecimal failed = BigDecimal.ZERO;

        for (Settlement s : list) {
            switch (s.getStatus()) {
                case ELIGIBLE -> eligible = eligible.add(s.getNetPayableAmount());
                case PENDING -> awaiting = awaiting.add(s.getNetPayableAmount());
                case PROCESSING -> processing = processing.add(s.getNetPayableAmount());
                case COMPLETED -> completed = completed.add(s.getNetPayableAmount());
                case FAILED -> failed = failed.add(s.getNetPayableAmount());
                default -> {
                }
            }
        }

        return new SettlementSummaryDto(
                payoutGatewayStatusDto(),
                eligible,
                awaiting,
                processing,
                completed,
                failed,
                list.stream().map(this::toSettlementDto).toList());
    }

    @Transactional
    @PreAuthorize("hasRole('FARMER')")
    public SettlementDto requestSettlement(AuthenticatedPrincipal principal, RequestSettlementRequest request) {
        Farmer farmer = identityResolver.requireActiveFarmer(principal);
        Order order = orderRepository.findById(request.orderId())
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        Farmer orderFarmer = resolveOrderFarmer(order);
        if (!Objects.equals(orderFarmer.getId(), farmer.getId())) {
            throw new AccessDeniedException("Order does not belong to this farmer");
        }
        if (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()) {
            Optional<Settlement> existing = settlementRepository.findByIdempotencyKey(request.idempotencyKey().trim());
            if (existing.isPresent()) {
                boolean sameFarmer = Objects.equals(existing.get().getFarmer().getId(), farmer.getId());
                boolean sameOrder = settlementItemRepository.findBySettlementId(existing.get().getId()).stream()
                        .anyMatch(item -> Objects.equals(item.getOrder().getId(), order.getId()));
                if (!sameFarmer || !sameOrder) {
                    throw new IllegalStateException("Idempotency key is already associated with another settlement");
                }
                return toSettlementDto(existing.get());
            }
        }
        if (settlementItemRepository.findByOrderId(order.getId()).isPresent()) {
            throw new IllegalStateException("Settlement already exists for order " + order.getOrderNumber());
        }

        Payment verifiedPayment = paymentRepository.findByOrderIdOrderByCreatedAtDesc(order.getId()).stream()
                .filter(p -> p.getStatus() == PaymentStatus.SUCCESSFUL
                        || p.getStatus() == PaymentStatus.PARTIALLY_REFUNDED)
                .findFirst()
                .orElseThrow(
                        () -> new IllegalStateException("Order must have a verified buyer payment before settlement"));

        PlatformFeeConfig feeCfg = getOrCreateDefaultFeeConfig();
        BigDecimal gross = verifiedPayment.getPaymentAmount().subtract(verifiedPayment.getRefundedAmount());
        BigDecimal fee = gross.multiply(feeCfg.getPlatformFeePercent())
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        BigDecimal tax = fee.multiply(feeCfg.getTaxPercent())
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        BigDecimal totalDeduction = fee.add(tax);
        BigDecimal net = gross.subtract(totalDeduction).max(BigDecimal.ZERO);

        Settlement s = new Settlement();
        s.setSettlementReference("STL-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase());
        s.setIdempotencyKey(trimToNull(request.idempotencyKey()));
        s.setFarmer(farmer);
        s.setPayoutAccount(payoutAccountRepository.findFirstByFarmerIdAndPrimaryTrueOrderByCreatedAtDesc(farmer.getId())
                .orElse(null));
        s.setPeriodLabel(trimToNull(request.periodLabel()));
        s.setGrossAmount(gross);
        s.setPlatformFeeAmount(fee);
        s.setDeductionAmount(tax);
        s.setAdjustmentAmount(BigDecimal.ZERO);
        s.setNetPayableAmount(net);
        s.setCurrency(verifiedPayment.getCurrency());
        s.setPayoutProvider(gatewayProvider.providerName());
        s.setStatus(SettlementStatus.PENDING);
        s.setInitiatedAt(Instant.now());
        s = settlementRepository.save(s);

        SettlementItem si = new SettlementItem();
        si.setSettlement(s);
        si.setOrder(order);
        si.setPayment(verifiedPayment);
        si.setGrossAmount(gross);
        si.setFeeAmount(fee);
        si.setDeductionAmount(tax);
        si.setNetAmount(net);
        settlementItemRepository.save(si);

        recordAudit(userRepository.findById(principal.userId()).orElseThrow(),
                "SETTLEMENT_REQUESTED", "SETTLEMENT", s.getId());
        return toSettlementDto(s);
    }

    // -------------------------------------------------------------------------
    // Transaction Ledger (Immutable, paginated + CSV export)
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('FARMER')")
    public TransactionPageDto listFarmerTransactions(AuthenticatedPrincipal principal, int page, int size) {
        Farmer farmer = identityResolver.requireActiveFarmer(principal);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        Page<FinancialTransaction> pg = transactionRepository.findByFarmerId(
                farmer.getId(), PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt")));
        return new TransactionPageDto(
                pg.getContent().stream().map(this::toTxDto).toList(),
                pg.getNumber(), pg.getSize(), pg.getTotalElements(), pg.getTotalPages());
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('FARMER')")
    public String exportFarmerTransactionsCsv(AuthenticatedPrincipal principal) {
        Farmer farmer = identityResolver.requireActiveFarmer(principal);
        List<FinancialTransaction> list = transactionRepository.findByFarmerIdOrderByCreatedAtDesc(farmer.getId());
        StringBuilder sb = new StringBuilder(
                "TransactionRef,OrderNumber,Category,Direction,Amount,Currency,Status,Date,Description\n");
        for (FinancialTransaction tx : list) {
            String orderNo = tx.getOrder() != null ? tx.getOrder().getOrderNumber() : "";
            String desc = tx.getDescription().replace("\"", "\"\"");
            sb.append(tx.getTransactionReference()).append(',')
                    .append(orderNo).append(',')
                    .append(tx.getCategory().name()).append(',')
                    .append(tx.getDirection().name()).append(',')
                    .append(tx.getAmount().toPlainString()).append(',')
                    .append(tx.getCurrency()).append(',')
                    .append(tx.getStatus()).append(',')
                    .append(tx.getCreatedAt()).append(',')
                    .append('"').append(desc).append('"').append('\n');
        }
        return sb.toString();
    }

    // -------------------------------------------------------------------------
    // Invoices & Receipts
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('FARMER')")
    public List<InvoiceDto> listFarmerInvoices(AuthenticatedPrincipal principal) {
        Farmer farmer = identityResolver.requireActiveFarmer(principal);
        return invoiceRepository.findByFarmerIdOrderByIssuedAtDesc(farmer.getId())
                .stream().map(this::toInvoiceDto).toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('BUYER')")
    public List<InvoiceDto> listBuyerInvoices(AuthenticatedPrincipal principal) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        return invoiceRepository.findByBuyerIdOrderByIssuedAtDesc(buyer.getId())
                .stream().map(this::toInvoiceDto).toList();
    }

    @Transactional
    @PreAuthorize("hasAnyRole('FARMER','BUYER')")
    public InvoiceDto generateOrderInvoice(AuthenticatedPrincipal principal, Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        Farmer farmer = resolveOrderFarmer(order);
        String role = principal.activeRole();
        if ("FARMER".equals(role)
                && !Objects.equals(farmer.getId(), identityResolver.requireActiveFarmer(principal).getId())) {
            throw new AccessDeniedException("Not authorized");
        }
        if ("BUYER".equals(role)
                && !Objects.equals(order.getBuyer().getId(), identityResolver.requireActiveBuyer(principal).getId())) {
            throw new AccessDeniedException("Not authorized");
        }
        Payment latest = paymentRepository.findByOrderIdOrderByCreatedAtDesc(order.getId()).stream().findFirst()
                .orElse(null);
        return toInvoiceDto(ensureInvoiceForOrder(order, latest, "ORDER_INVOICE"));
    }

    // -------------------------------------------------------------------------
    // Refunds & Financial Disputes
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('FARMER')")
    public List<RefundDto> listFarmerRefunds(AuthenticatedPrincipal principal) {
        Farmer farmer = identityResolver.requireActiveFarmer(principal);
        return refundRepository.findByFarmerIdOrderByCreatedAtDesc(farmer.getId())
                .stream().map(this::toRefundDto).toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('BUYER')")
    public List<RefundDto> listBuyerRefunds(AuthenticatedPrincipal principal) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        return refundRepository.findByBuyerIdOrderByCreatedAtDesc(buyer.getId())
                .stream().map(this::toRefundDto).toList();
    }

    @Transactional
    @PreAuthorize("hasAnyRole('FARMER','BUYER')")
    public RefundDto requestRefund(AuthenticatedPrincipal principal, CreateRefundRequest request) {
        Payment payment = paymentRepository.findByIdForUpdate(request.paymentId())
                .orElseThrow(() -> new IllegalArgumentException("Payment not found"));
        String role = principal.activeRole();
        if ("FARMER".equals(role) && !Objects.equals(payment.getFarmer().getId(),
                identityResolver.requireActiveFarmer(principal).getId())) {
            throw new AccessDeniedException("Not authorized");
        }
        if ("BUYER".equals(role) && !Objects.equals(payment.getBuyer().getId(),
                identityResolver.requireActiveBuyer(principal).getId())) {
            throw new AccessDeniedException("Not authorized");
        }

        if (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()) {
            Optional<Refund> existing = refundRepository.findByIdempotencyKey(request.idempotencyKey().trim());
            if (existing.isPresent()) {
                if (!Objects.equals(existing.get().getPayment().getId(), payment.getId())) {
                    throw new IllegalStateException("Idempotency key is already associated with another refund");
                }
                return toRefundDto(existing.get());
            }
        }

        if (payment.getStatus() != PaymentStatus.SUCCESSFUL
                && payment.getStatus() != PaymentStatus.PARTIALLY_REFUNDED) {
            throw new IllegalStateException("Refunds require a verified successful payment");
        }

        BigDecimal pendingRefunds = refundRepository.findByPaymentIdOrderByCreatedAtDesc(payment.getId()).stream()
                .filter(r -> Set.of(RefundStatus.REQUESTED, RefundStatus.UNDER_REVIEW,
                        RefundStatus.APPROVED, RefundStatus.PROCESSING).contains(r.getStatus()))
                .map(r -> r.getRefundAmount())
                .reduce(BigDecimal.ZERO, (a, b) -> a.add(b));
        BigDecimal remaining = payment.getPaymentAmount()
                .subtract(payment.getRefundedAmount())
                .subtract(pendingRefunds);
        if (request.refundAmount().compareTo(remaining) > 0) {
            throw new IllegalArgumentException(
                    "Refund amount exceeds remaining refundable balance (" + remaining + ")");
        }

        User actor = userRepository.findById(principal.userId()).orElseThrow();
        Refund r = new Refund();
        r.setRefundReference("REF-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase());
        r.setIdempotencyKey(trimToNull(request.idempotencyKey()));
        r.setPayment(payment);
        r.setOrder(payment.getOrder());
        r.setFarmer(payment.getFarmer());
        r.setBuyer(payment.getBuyer());
        r.setRequestedByUser(actor);
        r.setRefundAmount(request.refundAmount());
        r.setCurrency(payment.getCurrency());
        r.setReason(request.reason().trim());
        r.setStatus(RefundStatus.REQUESTED);
        r = refundRepository.save(r);
        recordAudit(actor, "REFUND_REQUESTED", "REFUND", r.getId());
        notifyUser(payment.getFarmer().getRoleAccount().getUser(), "REFUND_REQUESTED",
                "Refund requested for " + payment.getOrder().getOrderNumber(),
                "A refund request of INR " + r.getRefundAmount() + " is awaiting review.");
        return toRefundDto(r);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('FARMER')")
    public List<FinancialDisputeDto> listFarmerDisputes(AuthenticatedPrincipal principal) {
        Farmer farmer = identityResolver.requireActiveFarmer(principal);
        return disputeRepository.findByFarmerIdOrderByCreatedAtDesc(farmer.getId())
                .stream().map(this::toDisputeDto).toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('BUYER')")
    public List<FinancialDisputeDto> listBuyerDisputes(AuthenticatedPrincipal principal) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        return disputeRepository.findByBuyerIdOrderByCreatedAtDesc(buyer.getId())
                .stream().map(this::toDisputeDto).toList();
    }

    @Transactional
    @PreAuthorize("hasAnyRole('FARMER','BUYER')")
    public FinancialDisputeDto createDispute(AuthenticatedPrincipal principal, CreateFinancialDisputeRequest request) {
        Order order = orderRepository.findById(request.orderId())
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        Farmer farmer = resolveOrderFarmer(order);
        String role = principal.activeRole();
        if ("FARMER".equals(role)) {
            if (!Objects.equals(farmer.getId(), identityResolver.requireActiveFarmer(principal).getId())) {
                throw new AccessDeniedException("Not authorized");
            }
        } else if ("BUYER".equals(role)) {
            if (!Objects.equals(order.getBuyer().getId(), identityResolver.requireActiveBuyer(principal).getId())) {
                throw new AccessDeniedException("Not authorized");
            }
        } else {
            throw new AccessDeniedException("Not authorized");
        }

        if (order.getStatus() == OrderStatus.PENDING || order.getStatus() == OrderStatus.AGGREGATING) {
            throw new IllegalStateException("Financial dispute cannot be opened while order is in status " + order.getStatus().name());
        }

        Payment validatedPayment = null;
        if (request.paymentId() != null) {
            validatedPayment = paymentRepository.findById(request.paymentId())
                    .orElseThrow(() -> new IllegalArgumentException("Payment not found"));
            if ("FARMER".equals(role) && !Objects.equals(validatedPayment.getFarmer().getId(), farmer.getId())) {
                throw new AccessDeniedException("Not authorized to dispute this payment");
            }
            if ("BUYER".equals(role) && !Objects.equals(validatedPayment.getBuyer().getId(), order.getBuyer().getId())) {
                throw new AccessDeniedException("Not authorized to dispute this payment");
            }
            if (validatedPayment.getOrder() == null || !Objects.equals(validatedPayment.getOrder().getId(), order.getId())) {
                throw new IllegalArgumentException("Payment does not belong to the specified order");
            }
            if (validatedPayment.getStatus() == PaymentStatus.CREATED
                    || validatedPayment.getStatus() == PaymentStatus.CANCELLED) {
                throw new IllegalStateException("Financial dispute is not permitted for payment in status " + validatedPayment.getStatus().name());
            }
        } else if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new IllegalStateException("Financial dispute on a cancelled order requires a linked payment");
        }

        if (request.disputedAmount() != null) {
            if (request.disputedAmount().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Disputed amount must be greater than zero");
            }
            BigDecimal maxAllowed = validatedPayment != null ? validatedPayment.getPaymentAmount() : order.getTotalAmount();
            if (maxAllowed != null && request.disputedAmount().compareTo(maxAllowed) > 0) {
                throw new IllegalArgumentException("Disputed amount exceeds order or payment amount");
            }
        }

        EnumSet<FinancialDisputeStatus> activeDisputeStatuses = EnumSet.of(
                FinancialDisputeStatus.OPEN,
                FinancialDisputeStatus.UNDER_REVIEW,
                FinancialDisputeStatus.AWAITING_INFO
        );
        if (validatedPayment != null
                && disputeRepository.existsByPaymentIdAndStatusIn(validatedPayment.getId(), activeDisputeStatuses)) {
            throw new IllegalStateException("An active financial dispute already exists for this payment");
        }
        if (disputeRepository.existsByOrderIdAndRaisedByRoleAndStatusIn(order.getId(), role, activeDisputeStatuses)) {
            throw new IllegalStateException("An active financial dispute already exists for this order");
        }

        User actor = userRepository.findById(principal.userId()).orElseThrow();

        FinancialDispute d = new FinancialDispute();
        d.setDisputeReference("DSP-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase());
        d.setOrder(order);
        d.setPayment(validatedPayment);
        d.setFarmer(farmer);
        d.setBuyer(order.getBuyer());
        d.setRaisedByUser(actor);
        d.setRaisedByRole(role);
        d.setSubject(request.subject().trim());
        d.setDescription(request.description().trim());
        d.setDisputedAmount(request.disputedAmount());
        d.setStatus(FinancialDisputeStatus.OPEN);
        d = disputeRepository.save(d);

        recordAudit(actor, "FINANCIAL_DISPUTE_OPENED", "FINANCIAL_DISPUTE", d.getId());
        User counterparty = "BUYER".equals(role)
                ? farmer.getRoleAccount().getUser()
                : order.getBuyer().getRoleAccount().getUser();
        notifyUser(counterparty, "FINANCIAL_DISPUTE_OPENED",
                "Payment dispute opened for " + order.getOrderNumber(),
                d.getSubject());
        return toDisputeDto(d);
    }

    // -------------------------------------------------------------------------
    // Payout Account Settings (Masked Only — Farmer Only)
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('FARMER')")
    public List<PayoutAccountDto> listFarmerPayoutAccounts(AuthenticatedPrincipal principal) {
        Farmer farmer = identityResolver.requireActiveFarmer(principal);
        return payoutAccountRepository.findByFarmerIdOrderByCreatedAtDesc(farmer.getId())
                .stream().map(this::toPayoutDto).toList();
    }

    @Transactional
    @PreAuthorize("hasRole('FARMER')")
    public PayoutAccountDto saveFarmerPayoutAccount(AuthenticatedPrincipal principal,
            SavePayoutAccountRequest request) {
        Farmer farmer = identityResolver.requireActiveFarmer(principal);
        String digits = request.accountNumber().trim();
        String last4 = digits.substring(digits.length() - 4);
        String masked = "X".repeat(Math.max(4, digits.length() - 4)) + last4;
        String upiMasked = request.upiId() == null || request.upiId().isBlank() ? null
                : maskUpi(request.upiId().trim());

        for (PayoutAccount old : payoutAccountRepository.findByFarmerIdOrderByCreatedAtDesc(farmer.getId())) {
            if (old.isPrimary()) {
                old.setPrimary(false);
                payoutAccountRepository.save(old);
            }
        }

        PayoutAccount acc = new PayoutAccount();
        acc.setFarmer(farmer);
        acc.setAccountHolderName(request.accountHolderName().trim());
        acc.setBankName(request.bankName().trim());
        acc.setIfscCode(request.ifscCode().trim().toUpperCase());
        acc.setAccountNumberMasked(masked);
        acc.setAccountNumberLast4(last4);
        acc.setAccountNumberHash(sha256Hex(digits));
        acc.setUpiIdMasked(upiMasked);
        acc.setVerificationStatus(PayoutVerificationStatus.PENDING);
        acc.setPrimary(true);
        acc = payoutAccountRepository.save(acc);

        recordAudit(userRepository.findById(principal.userId()).orElseThrow(),
                "PAYOUT_ACCOUNT_ADDED", "PAYOUT_ACCOUNT", acc.getId());
        return toPayoutDto(acc);
    }

    // -------------------------------------------------------------------------
    // Admin Financial Controls
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public PlatformFeeConfigDto getPlatformFeeConfig() {
        PlatformFeeConfig c = readDefaultFeeConfig();
        return new PlatformFeeConfigDto(c.getId(), c.getConfigKey(), c.getPlatformFeePercent(),
                c.getTaxPercent(), c.getSettlementHoldDays(), c.isActive(), c.getNotes(), c.getUpdatedAt());
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public PlatformFeeConfigDto updatePlatformFeeConfig(AuthenticatedPrincipal principal, UpdatePlatformFeeConfigRequest req) {
        PlatformFeeConfig c = getOrCreateDefaultFeeConfig();
        c.setPlatformFeePercent(req.platformFeePercent());
        c.setTaxPercent(req.taxPercent());
        c.setSettlementHoldDays(req.settlementHoldDays());
        c.setNotes(trimToNull(req.notes()));
        c.setUpdatedByUser(userRepository.findById(principal.userId()).orElseThrow());
        c = feeConfigRepository.save(c);
        recordAudit(c.getUpdatedByUser(), "PLATFORM_FEE_CONFIG_UPDATED", "PLATFORM_FEE_CONFIG", c.getId());
        return getPlatformFeeConfig();
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public RefundDto decideRefund(AuthenticatedPrincipal principal, Long refundId, AdminRefundDecisionRequest req) {
        Refund r = refundRepository.findById(refundId)
                .orElseThrow(() -> new IllegalArgumentException("Refund not found"));
        if ((req.status() == RefundStatus.PROCESSING || req.status() == RefundStatus.COMPLETED)
                && !gatewayProvider.supportsVerifiedRefundProcessing()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, gatewayProvider.configurationMessage());
        }
        if (r.getStatus() == RefundStatus.COMPLETED && req.status() != RefundStatus.COMPLETED) {
            throw new IllegalStateException("A completed refund cannot be changed");
        }
        if (r.getStatus() == RefundStatus.COMPLETED) {
            return toRefundDto(r);
        }
        User admin = userRepository.findById(principal.userId()).orElseThrow();
        r.setStatus(req.status());
        r.setProviderRefundRef(trimToNull(req.providerRefundRef()));
        r.setResolutionNote(req.resolutionNote().trim());
        r.setResolvedByUser(admin);
        r.setResolvedAt(Instant.now());

        if (req.status() == RefundStatus.COMPLETED) {
            Payment p = r.getPayment();
            BigDecimal nextRefunded = p.getRefundedAmount().add(r.getRefundAmount());
            if (nextRefunded.compareTo(p.getPaymentAmount()) > 0) {
                throw new IllegalStateException("Total refunded amount would exceed original payment amount");
            }
            p.setRefundedAmount(nextRefunded);
            p.setStatus(nextRefunded.compareTo(p.getPaymentAmount()) == 0
                    ? PaymentStatus.REFUNDED
                    : PaymentStatus.PARTIALLY_REFUNDED);
            paymentRepository.save(p);

            postLedgerEntry(p.getOrder(), p, null, p.getFarmer(), p.getBuyer(),
                    FinancialTransactionCategory.REFUND, EntryDirection.DEBIT,
                    r.getRefundAmount(), r.getCurrency(),
                    "Completed refund " + r.getRefundReference() + ": " + r.getReason(),
                    r.getProviderRefundRef());
        }
        r = refundRepository.save(r);
        recordAudit(admin, "REFUND_" + req.status().name(), "REFUND", r.getId());
        notifyUser(r.getBuyer().getRoleAccount().getUser(), "REFUND_" + req.status().name(),
                "Refund " + req.status().name().toLowerCase(Locale.ROOT) + " for " + r.getOrder().getOrderNumber(),
                r.getResolutionNote());
        return toRefundDto(r);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public SettlementDto updateSettlementStatus(AuthenticatedPrincipal principal, Long settlementId,
            AdminSettlementUpdateRequest req) {
        if ((req.status() == SettlementStatus.PROCESSING || req.status() == SettlementStatus.COMPLETED)
                && !gatewayProvider.supportsPayoutProcessing()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, gatewayProvider.configurationMessage());
        }
        Settlement s = settlementRepository.findById(settlementId)
                .orElseThrow(() -> new IllegalArgumentException("Settlement not found"));
        User admin = userRepository.findById(principal.userId()).orElseThrow();
        s.setStatus(req.status());
        if (trimToNull(req.payoutReference()) != null) {
            s.setPayoutReference(trimToNull(req.payoutReference()));
        }
        s.setFailureReason(trimToNull(req.failureReason()));
        if (req.status() == SettlementStatus.COMPLETED) {
            s.setCompletedAt(Instant.now());
            postLedgerEntry(null, null, s, s.getFarmer(), null,
                    FinancialTransactionCategory.SETTLEMENT, EntryDirection.DEBIT,
                    s.getNetPayableAmount(), s.getCurrency(),
                    "Settlement payout completed: " + s.getSettlementReference(),
                    s.getPayoutReference());
            notifyUser(s.getFarmer().getRoleAccount().getUser(), "SETTLEMENT_COMPLETED",
                    "Payout completed: " + s.getSettlementReference(),
                    "INR " + s.getNetPayableAmount() + " settled.");
        }
        s = settlementRepository.save(s);
        recordAudit(admin, "SETTLEMENT_" + req.status().name(), "SETTLEMENT", s.getId());
        return toSettlementDto(s);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public FinancialDisputeDto decideDispute(AuthenticatedPrincipal principal, Long disputeId,
            AdminDisputeDecisionRequest req) {
        FinancialDispute d = disputeRepository.findById(disputeId)
                .orElseThrow(() -> new IllegalArgumentException("Financial dispute not found"));
        User admin = userRepository.findById(principal.userId()).orElseThrow();
        d.setStatus(req.status());
        d.setResolutionNote(req.resolutionNote().trim());
        d.setResolvedByUser(admin);
        d.setResolvedAt(Instant.now());
        d = disputeRepository.save(d);
        recordAudit(admin, "DISPUTE_" + req.status().name(), "FINANCIAL_DISPUTE", d.getId());
        notifyUser(d.getBuyer().getRoleAccount().getUser(), "DISPUTE_" + req.status().name(),
                "Dispute status updated for " + d.getOrder().getOrderNumber(),
                d.getResolutionNote());
        notifyUser(d.getFarmer().getRoleAccount().getUser(), "DISPUTE_" + req.status().name(),
                "Dispute status updated for " + d.getOrder().getOrderNumber(),
                d.getResolutionNote());
        return toDisputeDto(d);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public PayoutAccountDto verifyPayoutAccount(AuthenticatedPrincipal principal, Long accountId,
            AdminPayoutVerifyRequest req) {
        PayoutAccount acc = payoutAccountRepository.findById(accountId)
                .orElseThrow(() -> new IllegalArgumentException("Payout account not found"));
        acc.setVerificationStatus(req.status());
        acc.setVerificationNote(trimToNull(req.note()));
        if (req.status() == PayoutVerificationStatus.VERIFIED) {
            acc.setVerifiedAt(Instant.now());
        }
        acc = payoutAccountRepository.save(acc);
        recordAudit(userRepository.findById(principal.userId()).orElseThrow(),
                "PAYOUT_ACCOUNT_" + req.status().name(), "PAYOUT_ACCOUNT", acc.getId());
        return toPayoutDto(acc);
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private static PlatformFeeConfig buildDefaultFeeConfigEntity() {
        PlatformFeeConfig c = new PlatformFeeConfig();
        c.setConfigKey("DEFAULT");
        c.setPlatformFeePercent(BigDecimal.ZERO);
        c.setTaxPercent(BigDecimal.ZERO);
        c.setSettlementHoldDays(0);
        c.setActive(true);
        return c;
    }

    private PlatformFeeConfig readDefaultFeeConfig() {
        return feeConfigRepository.findByConfigKey("DEFAULT")
                .orElseGet(FinanceService::buildDefaultFeeConfigEntity);
    }

    @Transactional
    public PlatformFeeConfig getOrCreateDefaultFeeConfig() {
        return feeConfigRepository.findByConfigKey("DEFAULT").orElseGet(() -> {
            try {
                return feeConfigRepository.saveAndFlush(buildDefaultFeeConfigEntity());
            } catch (DataIntegrityViolationException ex) {
                return feeConfigRepository.findByConfigKey("DEFAULT").orElseThrow(() -> ex);
            }
        });
    }

    private Farmer resolveOrderFarmer(Order order) {
        return order.getItems().stream()
                .map(item -> item.getSupplyListing().getFarmer())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Order has no associated farmer item"));
    }

    private Invoice ensureInvoiceForOrder(Order order, Payment payment, String docType) {
        return invoiceRepository.findByOrderIdAndDocumentType(order.getId(), docType).orElseGet(() -> {
            Farmer farmer = resolveOrderFarmer(order);
            PlatformFeeConfig feeCfg = getOrCreateDefaultFeeConfig();
            BigDecimal gross = order.getTotalAmount();
            BigDecimal fee = gross.multiply(feeCfg.getPlatformFeePercent())
                    .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
            BigDecimal tax = fee.multiply(feeCfg.getTaxPercent())
                    .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);

            Invoice inv = new Invoice();
            inv.setInvoiceNumber((docType.equals("PAYMENT_RECEIPT") ? "RCP-" : "INV-")
                    + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
            inv.setOrder(order);
            inv.setPayment(payment);
            inv.setFarmer(farmer);
            inv.setBuyer(order.getBuyer());
            inv.setDocumentType(docType);
            inv.setSellerName(farmer.getRoleAccount().getUser().getFullName());
            inv.setBuyerName(order.getBuyer().getOrganizationName() != null
                    ? order.getBuyer().getOrganizationName()
                    : order.getBuyer().getName());
            inv.setGrossAmount(gross);
            inv.setFeeAmount(fee);
            inv.setTaxAmount(tax);
            inv.setTotalAmount(gross);
            inv.setCurrency(order.getCurrency() != null ? order.getCurrency() : "INR");
            inv.setPaymentStatus(payment != null ? payment.getStatus().name()
                    : (order.getPaymentStatus() != null ? order.getPaymentStatus() : "PENDING"));
            return invoiceRepository.save(inv);
        });
    }

    private void postLedgerEntry(
            Order order,
            Payment payment,
            Settlement settlement,
            Farmer farmer,
            Buyer buyer,
            FinancialTransactionCategory category,
            EntryDirection direction,
            BigDecimal amount,
            String currency,
            String description,
            String externalRef) {
        FinancialTransaction tx = new FinancialTransaction();
        tx.setTransactionReference("TXN-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase());
        tx.setOrder(order);
        tx.setPayment(payment);
        tx.setSettlement(settlement);
        tx.setFarmer(farmer);
        tx.setBuyer(buyer);
        tx.setCategory(category);
        tx.setDirection(direction);
        tx.setAmount(amount);
        tx.setCurrency(currency != null ? currency : "INR");
        tx.setDescription(description);
        tx.setExternalReference(externalRef);
        tx.setStatus("POSTED");
        transactionRepository.save(tx);
    }

    private GatewayStatusDto gatewayStatusDto() {
        boolean supported = gatewayProvider.isConfigured()
                && gatewayProvider.supportsPaymentInitiation()
                && gatewayProvider.supportsProviderWebhookVerification();
        return new GatewayStatusDto(
                supported,
                gatewayProvider.providerName(),
                gatewayProvider.configurationMessage());
    }

    private GatewayStatusDto payoutGatewayStatusDto() {
        boolean supported = gatewayProvider.isConfigured() && gatewayProvider.supportsPayoutProcessing();
        return new GatewayStatusDto(
                supported,
                gatewayProvider.providerName(),
                supported
                        ? "Verified payout processing is available."
                        : "Payout processing is unavailable because no verified payout adapter is integrated.");
    }

    private PaymentDto toPaymentDto(Payment p) {
        return new PaymentDto(
                p.getId(), p.getPaymentReference(), p.getOrder().getId(), p.getOrder().getOrderNumber(),
                p.getBuyer().getId(),
                p.getBuyer().getOrganizationName() != null ? p.getBuyer().getOrganizationName()
                        : p.getBuyer().getName(),
                p.getFarmer().getId(), p.getFarmer().getRoleAccount().getUser().getFullName(),
                p.getGrossOrderAmount(), p.getPaymentAmount(), p.getRefundedAmount(),
                p.getCurrency(), p.getPaymentMethod(), p.getGatewayProvider(),
                p.getGatewayOrderRef(), p.getGatewayPaymentRef(), p.getStatus(),
                p.getFailureReason(), p.getInitiatedAt(), p.getVerifiedAt(), p.getCreatedAt());
    }

    private SettlementDto toSettlementDto(Settlement s) {
        List<SettlementItemDto> items = settlementItemRepository.findBySettlementId(s.getId()).stream()
                .map(i -> new SettlementItemDto(i.getId(), i.getOrder().getId(), i.getOrder().getOrderNumber(),
                        i.getPayment() != null ? i.getPayment().getId() : null,
                        i.getGrossAmount(), i.getFeeAmount(), i.getDeductionAmount(), i.getNetAmount()))
                .toList();
        return new SettlementDto(
                s.getId(), s.getSettlementReference(), s.getFarmer().getId(), s.getPeriodLabel(),
                s.getGrossAmount(), s.getPlatformFeeAmount(), s.getDeductionAmount(),
                s.getAdjustmentAmount(), s.getNetPayableAmount(), s.getCurrency(),
                s.getPayoutProvider(), s.getPayoutReference(), s.getStatus(),
                s.getFailureReason(), s.getInitiatedAt(), s.getCompletedAt(), s.getCreatedAt(), items);
    }

    private FinancialActivityItemDto toTxDto(FinancialTransaction tx) {
        return toTxDto(tx, false);
    }

    private FinancialActivityItemDto toTxDto(FinancialTransaction tx, boolean buyerView) {
        String cp = buyerView
                ? (tx.getFarmer() != null ? tx.getFarmer().getRoleAccount().getUser().getFullName() : "Kisan Nexus")
                : (tx.getBuyer() != null
                        ? (tx.getBuyer().getOrganizationName() != null
                                ? tx.getBuyer().getOrganizationName()
                                : tx.getBuyer().getName())
                        : "Kisan Nexus");
        return new FinancialActivityItemDto(
                tx.getId(), tx.getTransactionReference(),
                tx.getOrder() != null ? tx.getOrder().getId() : null,
                tx.getOrder() != null ? tx.getOrder().getOrderNumber() : null,
                cp, tx.getCategory(), tx.getDirection(), tx.getAmount(),
                tx.getCurrency(), tx.getDescription(), tx.getStatus(), tx.getCreatedAt());
    }

    private InvoiceDto toInvoiceDto(Invoice inv) {
        return new InvoiceDto(
                inv.getId(), inv.getInvoiceNumber(), inv.getOrder().getId(), inv.getOrder().getOrderNumber(),
                inv.getPayment() != null ? inv.getPayment().getId() : null,
                inv.getDocumentType(), inv.getSellerName(), inv.getBuyerName(),
                inv.getGrossAmount(), inv.getFeeAmount(), inv.getTaxAmount(),
                inv.getTotalAmount(), inv.getCurrency(), inv.getPaymentStatus(), inv.getIssuedAt());
    }

    private RefundDto toRefundDto(Refund r) {
        return new RefundDto(
                r.getId(), r.getRefundReference(), r.getPayment().getId(), r.getPayment().getPaymentReference(),
                r.getOrder().getId(), r.getOrder().getOrderNumber(), r.getRefundAmount(),
                r.getCurrency(), r.getReason(), r.getStatus(), r.getProviderRefundRef(),
                r.getResolutionNote(), r.getResolvedAt(), r.getCreatedAt());
    }

    private FinancialDisputeDto toDisputeDto(FinancialDispute d) {
        return new FinancialDisputeDto(
                d.getId(), d.getDisputeReference(), d.getOrder().getId(), d.getOrder().getOrderNumber(),
                d.getPayment() != null ? d.getPayment().getId() : null,
                d.getRaisedByRole(), d.getRaisedByUser().getFullName(),
                d.getSubject(), d.getDescription(), d.getDisputedAmount(),
                d.getStatus(), d.getResolutionNote(), d.getResolvedAt(), d.getCreatedAt());
    }

    private PayoutAccountDto toPayoutDto(PayoutAccount a) {
        return new PayoutAccountDto(
                a.getId(), a.getAccountHolderName(), a.getBankName(), a.getIfscCode(),
                a.getAccountNumberMasked(), a.getAccountNumberLast4(), a.getUpiIdMasked(),
                a.getVerificationStatus(), a.getVerificationNote(), a.isPrimary(),
                a.getVerifiedAt(), a.getCreatedAt(), a.getUpdatedAt());
    }

    private void notifyUser(User user, String type, String title, String message) {
        Notification n = new Notification();
        n.setUser(user);
        n.setChannel(NotificationChannel.IN_APP);
        n.setNotificationType(type);
        n.setTitle(title);
        n.setBody(message);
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

    private static String trimToNull(String val) {
        if (val == null || val.isBlank())
            return null;
        return val.trim();
    }

    private static String maskUpi(String upi) {
        int idx = upi.indexOf('@');
        if (idx <= 1)
            return "***" + (idx >= 0 ? upi.substring(idx) : "");
        return upi.substring(0, 2) + "***" + upi.substring(idx);
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
