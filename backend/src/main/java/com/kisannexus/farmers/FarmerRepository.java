package com.kisannexus.farmers;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FarmerRepository extends JpaRepository<Farmer, Long> {

    Optional<Farmer> findByRoleAccountId(Long roleAccountId);

    Optional<Farmer> findByRoleAccountUserId(Long userId);
}