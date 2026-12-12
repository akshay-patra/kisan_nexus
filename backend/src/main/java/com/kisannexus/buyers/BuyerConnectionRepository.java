package com.kisannexus.buyers;

import com.kisannexus.common.enums.ConnectionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BuyerConnectionRepository extends JpaRepository<BuyerConnection, Long> {

    @Query("""
        SELECT c
        FROM BuyerConnection c
        JOIN FETCH c.buyer b
        JOIN FETCH b.roleAccount ra
        WHERE c.farmer.id = :farmerId
        ORDER BY c.updatedAt DESC
        """)
    List<BuyerConnection> findByFarmerIdWithBuyer(@Param("farmerId") Long farmerId);

    @Query("""
        SELECT c
        FROM BuyerConnection c
        JOIN FETCH c.farmer f
        JOIN FETCH f.roleAccount fra
        JOIN FETCH fra.user u
        WHERE c.buyer.id = :buyerId
        ORDER BY c.updatedAt DESC
        """)
    List<BuyerConnection> findByBuyerIdWithFarmer(@Param("buyerId") Long buyerId);

    Optional<BuyerConnection> findByFarmerIdAndBuyerId(Long farmerId, Long buyerId);

    Optional<BuyerConnection> findByIdAndFarmerId(Long id, Long farmerId);

    Optional<BuyerConnection> findByIdAndBuyerId(Long id, Long buyerId);

    long countByFarmerIdAndStatus(Long farmerId, ConnectionStatus status);
}
