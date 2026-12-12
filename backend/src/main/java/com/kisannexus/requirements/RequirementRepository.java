package com.kisannexus.requirements;

import com.kisannexus.common.enums.RequirementStatus;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RequirementRepository extends JpaRepository<BuyerRequirement, Long> {

    List<BuyerRequirement> findByBuyerId(Long buyerId);

    List<BuyerRequirement> findByBuyerRoleAccountId(Long roleAccountId);

    Optional<BuyerRequirement> findByIdAndBuyerRoleAccountId(Long id, Long roleAccountId);

    boolean existsByIdAndBuyerRoleAccountId(Long id, Long roleAccountId);

    List<BuyerRequirement> findByStatus(RequirementStatus status);

    List<BuyerRequirement> findByProductId(Long productId);

    List<BuyerRequirement> findByProductIdAndStatus(Long productId, RequirementStatus status);
}
