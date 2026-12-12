package com.kisannexus.finance;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PayoutAccountRepository extends JpaRepository<PayoutAccount, Long> {
    List<PayoutAccount> findByFarmerIdOrderByCreatedAtDesc(Long farmerId);
    Optional<PayoutAccount> findByIdAndFarmerId(Long id, Long farmerId);
    Optional<PayoutAccount> findFirstByFarmerIdAndPrimaryTrueOrderByCreatedAtDesc(Long farmerId);
}
