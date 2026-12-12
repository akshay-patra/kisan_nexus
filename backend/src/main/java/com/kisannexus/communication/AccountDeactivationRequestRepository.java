package com.kisannexus.communication;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AccountDeactivationRequestRepository extends JpaRepository<AccountDeactivationRequest, Long> {
    List<AccountDeactivationRequest> findByUserIdOrderByCreatedAtDesc(Long userId);
}
