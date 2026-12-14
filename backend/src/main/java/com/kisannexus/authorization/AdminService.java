package com.kisannexus.authorization;

import com.kisannexus.audit.AuditLog;
import com.kisannexus.audit.AuditLogRepository;
import com.kisannexus.authentication.RefreshTokenRepository;
import com.kisannexus.buyers.BuyerRepository;
import com.kisannexus.common.enums.*;
import com.kisannexus.communication.SupportTicketRepository;
import com.kisannexus.farmers.FarmerRepository;
import com.kisannexus.finance.FinancialDisputeRepository;
import com.kisannexus.finance.PaymentRepository;
import com.kisannexus.finance.SettlementRepository;
import com.kisannexus.fpos.FpoRepository;
import com.kisannexus.orders.OrderRepository;
import com.kisannexus.orders.OrderService;
import com.kisannexus.requirements.RequirementRepository;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.supply.SupplyListing;
import com.kisannexus.supply.SupplyRepository;
import com.kisannexus.supply.SupplyStatusHistory;
import com.kisannexus.supply.SupplyStatusHistoryRepository;
import com.kisannexus.users.RoleAccount;
import com.kisannexus.users.RoleAccountRepository;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final RoleAccountRepository roleAccountRepository;
    private final SupplyRepository supplyRepository;
    private final OrderRepository orderRepository;
    private final OrderService orderService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuditLogRepository auditLogRepository;
    private final FarmerRepository farmerRepository;
    private final BuyerRepository buyerRepository;
    private final FpoRepository fpoRepository;
    private final RequirementRepository requirementRepository;
    private final PaymentRepository paymentRepository;
    private final SettlementRepository settlementRepository;
    private final SupportTicketRepository ticketRepository;
    private final FinancialDisputeRepository disputeRepository;
    private final SupplyStatusHistoryRepository supplyStatusHistoryRepository;

    public AdminService(
            UserRepository userRepository,
            RoleAccountRepository roleAccountRepository,
            SupplyRepository supplyRepository,
            OrderRepository orderRepository,
            OrderService orderService,
            RefreshTokenRepository refreshTokenRepository,
            AuditLogRepository auditLogRepository,
            FarmerRepository farmerRepository,
            BuyerRepository buyerRepository,
            FpoRepository fpoRepository,
            RequirementRepository requirementRepository,
            PaymentRepository paymentRepository,
            SettlementRepository settlementRepository,
            SupportTicketRepository ticketRepository,
            FinancialDisputeRepository disputeRepository,
            SupplyStatusHistoryRepository supplyStatusHistoryRepository
    ) {
        this.userRepository = userRepository;
        this.roleAccountRepository = roleAccountRepository;
        this.supplyRepository = supplyRepository;
        this.orderRepository = orderRepository;
        this.orderService = orderService;
        this.refreshTokenRepository = refreshTokenRepository;
        this.auditLogRepository = auditLogRepository;
        this.farmerRepository = farmerRepository;
        this.buyerRepository = buyerRepository;
        this.fpoRepository = fpoRepository;
        this.requirementRepository = requirementRepository;
        this.paymentRepository = paymentRepository;
        this.settlementRepository = settlementRepository;
        this.ticketRepository = ticketRepository;
        this.disputeRepository = disputeRepository;
        this.supplyStatusHistoryRepository = supplyStatusHistoryRepository;
    }

    public record AdminPlatformOverview(
            long totalUsers,
            long farmersCount,
            long buyersCount,
            long fposCount,
            long activeSupplyListings,
            long pendingSupplyVerification,
            long buyerRequirementsCount,
            long totalOrders,
            long completedOrders,
            long totalPayments,
            long totalSettlements,
            long openSupportTickets,
            long openDisputesCount
    ) {
    }

    public record AdminDashboardSummary(
            long totalUsers,
            long totalSupplyListings,
            long totalOrders
    ) {
    }

    public record AdminRoleSummary(
            Long roleAccountId,
            UserRole role,
            RoleStatus roleStatus
    ) {
    }

    public record AdminUserSummary(
            Long id,
            String fullName,
            String mobileNumber,
            String email,
            IdentityStatus identityStatus,
            List<AdminRoleSummary> roles
    ) {
    }

    public record UpdateIdentityStatusRequest(IdentityStatus status, String reason) {
    }

    public record UpdateRoleStatusRequest(RoleStatus status, String reason) {
    }

    public record ModerateSupplyRequest(SupplyStatus status, String reason) {
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('admin:dashboard:read')")
    public AdminPlatformOverview getPlatformOverview() {
        long activeSupply = supplyRepository.findAll().stream()
                .filter(s -> s.getStatus() == SupplyStatus.AVAILABLE).count();
        long pendingSupply = supplyRepository.findAll().stream()
                .filter(s -> s.getStatus() == SupplyStatus.PENDING_VERIFICATION).count();
        long completedOrders = orderRepository.findAll().stream()
                .filter(o -> o.getStatus() == OrderStatus.COMPLETED || o.getStatus() == OrderStatus.DELIVERED).count();
        long openTickets = ticketRepository.findAll().stream()
                .filter(t -> t.getStatus() != SupportTicketStatus.CLOSED && t.getStatus() != SupportTicketStatus.RESOLVED).count();
        long openDisputes = disputeRepository.findAll().stream()
                .filter(d -> d.getStatus() != FinancialDisputeStatus.RESOLVED && d.getStatus() != FinancialDisputeStatus.CLOSED).count();
        return new AdminPlatformOverview(
                userRepository.count(),
                farmerRepository.count(),
                buyerRepository.count(),
                fpoRepository.count(),
                activeSupply,
                pendingSupply,
                requirementRepository.count(),
                orderRepository.count(),
                completedOrders,
                paymentRepository.count(),
                settlementRepository.count(),
                openTickets,
                openDisputes
        );
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('admin:dashboard:read')")
    public AdminDashboardSummary getDashboardSummary() {
        return new AdminDashboardSummary(
                userRepository.count(),
                supplyRepository.count(),
                orderRepository.count()
        );
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('admin:users:read')")
    public List<AdminUserSummary> listUsers() {
        return userRepository.findAll().stream()
                .map(this::toAdminUserSummary)
                .toList();
    }

    @Transactional
    @PreAuthorize("hasAuthority('admin:users:manage')")
    public AdminUserSummary updateIdentityStatus(
            Long userId,
            UpdateIdentityStatusRequest request,
            AuthenticatedPrincipal adminPrincipal
    ) {
        if (request == null || request.status() == null) {
            throw new IllegalArgumentException("Identity status is required");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        IdentityStatus previous = user.getIdentityStatus();
        user.setIdentityStatus(request.status());
        user = userRepository.save(user);

        if (request.status() != IdentityStatus.ACTIVE) {
            refreshTokenRepository.revokeActiveByUserId(user.getId(), Instant.now(), "ADMIN_USER_STATUS");
        }

        recordAudit(
                adminPrincipal.userId(),
                "ADMIN_UPDATE_IDENTITY_STATUS",
                "USER",
                user.getId(),
                "{\"from\":\"" + previous + "\",\"to\":\"" + request.status() + "\"}"
        );
        return toAdminUserSummary(user);
    }

    @Transactional
    @PreAuthorize("hasAuthority('admin:roles:manage')")
    public AdminRoleSummary updateRoleStatus(
            Long roleAccountId,
            UpdateRoleStatusRequest request,
            AuthenticatedPrincipal adminPrincipal
    ) {
        if (request == null || request.status() == null) {
            throw new IllegalArgumentException("Role status is required");
        }
        RoleAccount roleAccount = roleAccountRepository.findById(roleAccountId)
                .orElseThrow(() -> new IllegalArgumentException("Role account not found"));
        RoleStatus previous = roleAccount.getRoleStatus();
        roleAccount.setRoleStatus(request.status());
        roleAccount = roleAccountRepository.save(roleAccount);

        if (request.status() != RoleStatus.ACTIVE) {
            refreshTokenRepository.revokeActiveByUserId(
                    roleAccount.getUser().getId(),
                    Instant.now(),
                    "ADMIN_ROLE_STATUS"
            );
        }

        recordAudit(
                adminPrincipal.userId(),
                "ADMIN_UPDATE_ROLE_STATUS",
                "ROLE_ACCOUNT",
                roleAccount.getId(),
                "{\"from\":\"" + previous + "\",\"to\":\"" + request.status() + "\"}"
        );
        return new AdminRoleSummary(roleAccount.getId(), roleAccount.getRole(), roleAccount.getRoleStatus());
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('admin:orders:read')")
    public List<OrderService.OrderResponse> listAllOrders(AuthenticatedPrincipal principal) {
        return orderRepository.findAll().stream()
                .map(o -> orderService.getOrderForPrincipal(o.getId(), principal))
                .toList();
    }

    @Transactional
    @PreAuthorize("hasAuthority('admin:supply:moderate')")
    public void moderateSupplyListing(
            Long listingId,
            ModerateSupplyRequest request,
            AuthenticatedPrincipal adminPrincipal
    ) {
        if (request == null || request.status() == null) {
            throw new IllegalArgumentException("Target supply status is required");
        }
        SupplyListing listing = supplyRepository.findById(listingId)
                .orElseThrow(() -> new IllegalArgumentException("Supply listing not found"));
        SupplyStatus previous = listing.getStatus();
        if (request.status() == SupplyStatus.AVAILABLE) {
            if (listing.getVerificationStatus() != SupplyEvidenceStatus.EVIDENCE_ACCEPTED
                    || listing.getVerifiedAt() == null) {
                throw new IllegalStateException("Supply listing cannot be made AVAILABLE without accepted verification");
            }
            if (listing.getInspectionStatus() == InspectionStatus.FAILED) {
                throw new IllegalStateException("Supply listing failed quality inspection and cannot be made AVAILABLE");
            }
        } else if (request.status() == SupplyStatus.REJECTED) {
            if (listing.getQuantityReserved() != null
                    && listing.getQuantityReserved().compareTo(java.math.BigDecimal.ZERO) > 0) {
                throw new IllegalStateException("Cannot reject supply listing with active reservations");
            }
            listing.setVerifiedAt(null);
            if (listing.getVerificationStatus() == SupplyEvidenceStatus.EVIDENCE_ACCEPTED) {
                listing.setVerificationStatus(SupplyEvidenceStatus.EVIDENCE_REJECTED);
            }
        }
        listing.setStatus(request.status());
        supplyRepository.save(listing);

        SupplyStatusHistory history = new SupplyStatusHistory();
        history.setSupplyListing(listing);
        userRepository.findById(adminPrincipal.userId()).ifPresent(history::setActorUser);
        history.setFromStatus(previous != null ? previous.name() : null);
        history.setToStatus(request.status().name());
        history.setReason("Moderated by admin");
        supplyStatusHistoryRepository.save(history);

        recordAudit(
                adminPrincipal.userId(),
                "ADMIN_MODERATE_SUPPLY",
                "SUPPLY_LISTING",
                listing.getId(),
                "{\"from\":\"" + previous + "\",\"to\":\"" + request.status() + "\"}"
        );
    }

    private AdminUserSummary toAdminUserSummary(User u) {
        List<AdminRoleSummary> roles = roleAccountRepository.findByUserId(u.getId()).stream()
                .map(r -> new AdminRoleSummary(r.getId(), r.getRole(), r.getRoleStatus()))
                .toList();
        return new AdminUserSummary(
                u.getId(),
                u.getFullName(),
                u.getMobileNumber(),
                u.getEmail(),
                u.getIdentityStatus(),
                roles
        );
    }

    private void recordAudit(Long actorUserId, String action, String entityType, Long entityId, String metadataJson) {
        AuditLog audit = new AuditLog();
        userRepository.findById(actorUserId).ifPresent(audit::setActorUser);
        audit.setAction(action);
        audit.setEntityType(entityType);
        audit.setEntityId(entityId);
        audit.setMetadataJson(metadataJson);
        auditLogRepository.save(audit);
    }
}
