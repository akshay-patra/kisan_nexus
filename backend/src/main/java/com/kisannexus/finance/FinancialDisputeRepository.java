package com.kisannexus.finance;

import com.kisannexus.common.enums.FinancialDisputeStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface FinancialDisputeRepository extends JpaRepository<FinancialDispute, Long> {
    List<FinancialDispute> findByFarmerIdOrderByCreatedAtDesc(Long farmerId);
    List<FinancialDispute> findByBuyerIdOrderByCreatedAtDesc(Long buyerId);
    Optional<FinancialDispute> findByIdAndFarmerId(Long id, Long farmerId);
    boolean existsByPaymentIdAndStatusIn(Long paymentId, Collection<FinancialDisputeStatus> statuses);
    boolean existsByOrderIdAndRaisedByRoleAndStatusIn(Long orderId, String raisedByRole, Collection<FinancialDisputeStatus> statuses);
}
