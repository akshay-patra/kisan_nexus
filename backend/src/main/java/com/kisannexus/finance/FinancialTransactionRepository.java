package com.kisannexus.finance;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface FinancialTransactionRepository extends JpaRepository<FinancialTransaction, Long> {
    List<FinancialTransaction> findByFarmerIdOrderByCreatedAtDesc(Long farmerId);
    Page<FinancialTransaction> findByFarmerId(Long farmerId, Pageable pageable);
    List<FinancialTransaction> findByBuyerIdOrderByCreatedAtDesc(Long buyerId);
    Page<FinancialTransaction> findByBuyerId(Long buyerId, Pageable pageable);
    List<FinancialTransaction> findByOrderIdOrderByCreatedAtDesc(Long orderId);
}
