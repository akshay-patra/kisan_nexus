package com.kisannexus.orders;

import com.kisannexus.common.enums.OrderStatus;
import com.kisannexus.common.enums.RequirementStatus;
import com.kisannexus.common.util.UnitConverter;
import com.kisannexus.requirements.BuyerRequirement;
import com.kisannexus.requirements.RequirementRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Keeps BuyerRequirement fulfillment status synchronized when linked orders are created or cancelled.
 */
@Service
public class RequirementFulfillmentService {

    private final RequirementRepository requirementRepository;
    private final OrderRepository orderRepository;

    public RequirementFulfillmentService(
            RequirementRepository requirementRepository,
            OrderRepository orderRepository
    ) {
        this.requirementRepository = requirementRepository;
        this.orderRepository = orderRepository;
    }

    @Transactional
    public void syncRequirementFulfillment(Long requirementId) {
        if (requirementId == null) {
            return;
        }
        BuyerRequirement req = requirementRepository.findByIdForUpdate(requirementId).orElse(null);
        if (req == null || req.getRequestedQuantity() == null
                || req.getRequestedQuantity().compareTo(BigDecimal.ZERO) <= 0
                || req.getUnit() == null) {
            return;
        }
        if (req.getStatus() == RequirementStatus.CANCELLED || req.getStatus() == RequirementStatus.EXPIRED
                || req.getStatus() == RequirementStatus.DRAFT) {
            return;
        }

        List<Order> activeOrders = orderRepository.findWithItemsByRequirementIdAndStatusNot(
                requirementId, OrderStatus.CANCELLED);

        BigDecimal fulfilledQty = BigDecimal.ZERO;
        for (Order order : activeOrders) {
            if (order.getItems() == null) continue;
            for (OrderItem item : order.getItems()) {
                if (item.getQuantity() != null && item.getUnit() != null
                        && UnitConverter.areCompatible(item.getUnit(), req.getUnit())) {
                    fulfilledQty = fulfilledQty.add(
                            UnitConverter.convert(item.getQuantity(), item.getUnit(), req.getUnit()));
                }
            }
        }

        RequirementStatus nextStatus;
        if (fulfilledQty.compareTo(BigDecimal.ZERO) <= 0) {
            nextStatus = RequirementStatus.OPEN;
        } else if (fulfilledQty.compareTo(req.getRequestedQuantity()) >= 0) {
            nextStatus = RequirementStatus.FULFILLED;
        } else {
            nextStatus = RequirementStatus.PARTIALLY_FULFILLED;
        }

        if (req.getStatus() != nextStatus) {
            req.setStatus(nextStatus);
            requirementRepository.save(req);
        }
    }
}
