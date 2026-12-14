package com.kisannexus.orders;

import com.kisannexus.common.enums.MembershipStatus;
import com.kisannexus.common.enums.OrderStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    List<Order> findByBuyerId(Long buyerId);

    List<Order> findByBuyerRoleAccountId(Long roleAccountId);

    Optional<Order> findByIdAndBuyerRoleAccountId(Long id, Long roleAccountId);

    boolean existsByIdAndBuyerRoleAccountId(Long id, Long roleAccountId);

    @Query("""
            SELECT DISTINCT o
            FROM Order o
            JOIN o.items oi
            WHERE oi.supplyListing.farmer.roleAccount.id = :roleAccountId
            """)
    List<Order> findDistinctByFarmerRoleAccountId(@Param("roleAccountId") Long roleAccountId);

    @Query("""
            SELECT DISTINCT o
            FROM Order o
            JOIN o.items oi
            JOIN com.kisannexus.fpos.FpoMember fm
              ON fm.fpo.id = oi.aggregation.fpo.id
            WHERE fm.roleAccount.id = :roleAccountId
              AND fm.membershipStatus = :membershipStatus
            """)
    List<Order> findDistinctByFpoMemberRoleAccountId(
            @Param("roleAccountId") Long roleAccountId,
            @Param("membershipStatus") MembershipStatus membershipStatus
    );

    List<Order> findByStatus(OrderStatus status);

    Optional<Order> findByOrderNumber(String orderNumber);

    boolean existsBySourceOfferId(Long sourceOfferId);

    @Query("""
            SELECT DISTINCT o
            FROM Order o
            LEFT JOIN FETCH o.items
            WHERE o.requirement.id = :requirementId
              AND o.status <> :excludedStatus
            """)
    List<Order> findWithItemsByRequirementIdAndStatusNot(
            @Param("requirementId") Long requirementId,
            @Param("excludedStatus") OrderStatus excludedStatus
    );

    @Query("""
            SELECT DISTINCT o
            FROM Order o
            JOIN o.items oi
            WHERE oi.supplyListing.farmer.id = :farmerId
            ORDER BY o.placedAt DESC
            """)
    List<Order> findByFarmerIdOrderByPlacedAtDesc(@Param("farmerId") Long farmerId);
}
