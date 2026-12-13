package com.kisannexus.buyers;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BuyerDeliveryAddressRepository extends JpaRepository<BuyerDeliveryAddress, Long> {

    List<BuyerDeliveryAddress> findByBuyerIdOrderByIsDefaultDescUpdatedAtDesc(Long buyerId);

    Optional<BuyerDeliveryAddress> findByIdAndBuyerId(Long id, Long buyerId);

    long countByBuyerId(Long buyerId);
}
