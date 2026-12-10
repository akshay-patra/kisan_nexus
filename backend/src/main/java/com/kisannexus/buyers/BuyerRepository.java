package com.kisannexus.buyers;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BuyerRepository extends JpaRepository<Buyer, Long> {

    Optional<Buyer> findByRoleAccountId(Long roleAccountId);

    Optional<Buyer> findByRoleAccountUserId(Long userId);
}