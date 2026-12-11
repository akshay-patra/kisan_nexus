package com.kisannexus.buyers;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BuyerRepository extends JpaRepository<Buyer, Long> {

// Commented by agent, reason: Buyer profile now links to RoleAccount instead of User directly
//     Optional<Buyer> findByUserId(Long userId);
// End commented by agent

    Optional<Buyer> findByRoleAccountId(Long roleAccountId);

    Optional<Buyer> findByRoleAccountUserId(Long userId);
}