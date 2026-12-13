package com.kisannexus.buyers;

import com.kisannexus.authorization.DomainIdentityResolver;
import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.enums.OrderQualityInspectionResult;
import com.kisannexus.common.enums.OrderStatus;
import com.kisannexus.common.enums.RoleStatus;
import com.kisannexus.common.enums.VerificationStatus;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.FarmerRepository;
import com.kisannexus.logistics.OrderQualityInspection;
import com.kisannexus.logistics.OrderQualityInspectionRepository;
import com.kisannexus.logistics.OrderQuantityVerification;
import com.kisannexus.logistics.OrderQuantityVerificationRepository;
import com.kisannexus.orders.Order;
import com.kisannexus.orders.OrderItem;
import com.kisannexus.orders.OrderRepository;
import com.kisannexus.security.AuthenticatedPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@Service
public class BuyerSupplierNetworkService {

    private static final ZoneId MARKET_ZONE = ZoneId.of("Asia/Kolkata");

    private final DomainIdentityResolver identityResolver;
    private final BuyerPreferredSupplierRepository preferredRepository;
    private final FarmerRepository farmerRepository;
    private final OrderRepository orderRepository;
    private final OrderQualityInspectionRepository inspectionRepository;
    private final OrderQuantityVerificationRepository quantityRepository;

    public BuyerSupplierNetworkService(
            DomainIdentityResolver identityResolver,
            BuyerPreferredSupplierRepository preferredRepository,
            FarmerRepository farmerRepository,
            OrderRepository orderRepository,
            OrderQualityInspectionRepository inspectionRepository,
            OrderQuantityVerificationRepository quantityRepository
    ) {
        this.identityResolver = identityResolver;
        this.preferredRepository = preferredRepository;
        this.farmerRepository = farmerRepository;
        this.orderRepository = orderRepository;
        this.inspectionRepository = inspectionRepository;
        this.quantityRepository = quantityRepository;
    }

    public record PreferredSupplierDto(
            Long supplierId,
            String name,
            String approximateLocation,
            VerificationStatus verificationStatus,
            Instant savedAt
    ) {
    }

    public record SupplierPerformanceDto(
            Long supplierId,
            String name,
            long totalOrders,
            long completedOrders,
            long cancelledOrders,
            long onTimeDeliveries,
            long lateDeliveries,
            long qualityObservationsWithoutIssue,
            long qualityObservationsWithIssue,
            long quantityDiscrepancies,
            boolean deliveryDataAvailable
    ) {
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('BUYER')")
    public List<PreferredSupplierDto> listPreferredSuppliers(AuthenticatedPrincipal principal) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        return preferredRepository.findByBuyerIdOrderByCreatedAtDesc(buyer.getId()).stream()
                .map(this::toPreferredSupplierDto)
                .toList();
    }

    @Transactional
    @PreAuthorize("hasRole('BUYER')")
    public PreferredSupplierDto addPreferredSupplier(AuthenticatedPrincipal principal, Long farmerId) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        Farmer farmer = farmerRepository.findById(farmerId)
                .orElseThrow(() -> new IllegalArgumentException("Supplier not found"));
        if (farmer.getRoleAccount().getRoleStatus() != RoleStatus.ACTIVE
                || farmer.getRoleAccount().getUser().getIdentityStatus() != IdentityStatus.ACTIVE) {
            throw new IllegalArgumentException("Supplier account is not active");
        }

        BuyerPreferredSupplier preferred = preferredRepository
                .findByBuyerIdAndFarmerId(buyer.getId(), farmerId)
                .orElseGet(() -> {
                    BuyerPreferredSupplier created = new BuyerPreferredSupplier();
                    created.setBuyer(buyer);
                    created.setFarmer(farmer);
                    return preferredRepository.save(created);
                });
        return toPreferredSupplierDto(preferred);
    }

    @Transactional
    @PreAuthorize("hasRole('BUYER')")
    public void removePreferredSupplier(AuthenticatedPrincipal principal, Long farmerId) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        preferredRepository.deleteByBuyerIdAndFarmerId(buyer.getId(), farmerId);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('BUYER')")
    public List<SupplierPerformanceDto> supplierPerformance(
            AuthenticatedPrincipal principal,
            LocalDate from,
            LocalDate to,
            String crop
    ) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("Start date must not be after end date");
        }

        Map<Long, PerformanceAccumulator> metrics = new HashMap<>();
        String cropFilter = crop == null || crop.isBlank() ? null : crop.trim().toLowerCase(Locale.ROOT);
        for (Order order : orderRepository.findByBuyerRoleAccountId(buyer.getRoleAccount().getId())) {
            if (order.getPlacedAt() == null) continue;
            LocalDate orderDate = order.getPlacedAt().atZone(MARKET_ZONE).toLocalDate();
            if (from != null && orderDate.isBefore(from) || to != null && orderDate.isAfter(to)) continue;
            List<OrderItem> matchingItems = order.getItems().stream()
                    .filter(item -> item.getSupplyListing() != null
                            && (cropFilter == null || item.getProductNameSnapshot().toLowerCase(Locale.ROOT).contains(cropFilter)))
                    .toList();
            if (matchingItems.isEmpty()) continue;

            List<OrderQualityInspection> inspections =
                    inspectionRepository.findByOrderItemOrderIdOrderByInspectedAtDesc(order.getId());
            List<OrderQuantityVerification> verifications =
                    quantityRepository.findByOrderItemOrderIdOrderByVerifiedAtDesc(order.getId());
            Set<Long> countedForOrder = new HashSet<>();
            for (OrderItem item : matchingItems) {
                Farmer farmer = item.getSupplyListing().getFarmer();
                Long supplierId = farmer.getId();
                PerformanceAccumulator metric = metrics.computeIfAbsent(
                        supplierId, ignored -> new PerformanceAccumulator(farmer));
                if (countedForOrder.add(supplierId)) {
                    metric.totalOrders++;
                    if (order.getStatus() == OrderStatus.COMPLETED) metric.completedOrders++;
                    if (order.getStatus() == OrderStatus.CANCELLED) metric.cancelledOrders++;
                    if (order.getDeliveredAt() != null && order.getExpectedPickupOrDeliveryDate() != null) {
                        if (!order.getDeliveredAt().atZone(MARKET_ZONE).toLocalDate()
                                .isAfter(order.getExpectedPickupOrDeliveryDate())) {
                            metric.onTimeDeliveries++;
                        } else {
                            metric.lateDeliveries++;
                        }
                    }
                }
                for (OrderQualityInspection inspection : inspections) {
                    if (!Objects.equals(inspection.getOrderItem().getId(), item.getId())) continue;
                    if (inspection.getResult() == OrderQualityInspectionResult.ISSUE_FOUND) {
                        metric.qualityObservationsWithIssue++;
                    } else if (inspection.getResult() == OrderQualityInspectionResult.NO_ISSUE) {
                        metric.qualityObservationsWithoutIssue++;
                    }
                }
                for (OrderQuantityVerification verification : verifications) {
                    if (!Objects.equals(verification.getOrderItem().getId(), item.getId())) continue;
                    if (verification.getRejectedQuantity().signum() > 0
                            || verification.getReceivedQuantity().compareTo(verification.getOrderedQuantitySnapshot()) != 0) {
                        metric.quantityDiscrepancies++;
                    }
                }
            }
        }

        return metrics.values().stream()
                .map(acc -> acc.toDto())
                .sorted(Comparator.comparing((SupplierPerformanceDto dto) -> dto.name(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private PreferredSupplierDto toPreferredSupplierDto(BuyerPreferredSupplier preferred) {
        Farmer farmer = preferred.getFarmer();
        return new PreferredSupplierDto(
                farmer.getId(),
                farmer.getRoleAccount().getUser().getFullName(),
                approximateLocation(farmer),
                farmer.getVerificationStatus(),
                preferred.getCreatedAt()
        );
    }

    private String approximateLocation(Farmer farmer) {
        String district = clean(farmer.getDistrict());
        String state = clean(farmer.getState());
        return district != null && state != null ? district + ", " + state
                : district != null ? district : state;
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static final class PerformanceAccumulator {
        private final Long supplierId;
        private final String name;
        private long totalOrders;
        private long completedOrders;
        private long cancelledOrders;
        private long onTimeDeliveries;
        private long lateDeliveries;
        private long qualityObservationsWithoutIssue;
        private long qualityObservationsWithIssue;
        private long quantityDiscrepancies;

        private PerformanceAccumulator(Farmer farmer) {
            this.supplierId = farmer.getId();
            this.name = farmer.getRoleAccount().getUser().getFullName();
        }

        private SupplierPerformanceDto toDto() {
            return new SupplierPerformanceDto(
                    supplierId, name, totalOrders, completedOrders, cancelledOrders, onTimeDeliveries,
                    lateDeliveries, qualityObservationsWithoutIssue, qualityObservationsWithIssue,
                    quantityDiscrepancies, onTimeDeliveries + lateDeliveries > 0
            );
        }
    }
}
