package com.kisannexus.farmers;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FarmerRepository extends JpaRepository<Farmer, Long> {

// Commented by agent, reason: Farmer profile now links to RoleAccount instead of User directly
//     Optional<Farmer> findByUserId(Long userId);
// End commented by agent

    Optional<Farmer> findByRoleAccountId(Long roleAccountId);

    Optional<Farmer> findByRoleAccountUserId(Long userId);
}