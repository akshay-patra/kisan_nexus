package com.kisannexus.orders;

import com.kisannexus.common.enums.MembershipStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    List<OrderItem> findByOrderId(Long orderId);

    List<OrderItem> findByOrderIdAndSupplyListingFarmerRoleAccountId(Long orderId, Long roleAccountId);

    boolean existsByOrderIdAndSupplyListingFarmerRoleAccountId(Long orderId, Long roleAccountId);

    @Query("""
            SELECT COUNT(oi) > 0
            FROM OrderItem oi
            JOIN com.kisannexus.fpos.FpoMember fm
              ON fm.fpo.id = oi.aggregation.fpo.id
            WHERE oi.order.id = :orderId
              AND fm.roleAccount.id = :roleAccountId
              AND fm.membershipStatus = :membershipStatus
            """)
    boolean existsFpoOrderAccess(
            @Param("orderId") Long orderId,
            @Param("roleAccountId") Long roleAccountId,
            @Param("membershipStatus") MembershipStatus membershipStatus
    );

    @Query("""
            SELECT oi
            FROM OrderItem oi
            JOIN com.kisannexus.fpos.FpoMember fm
              ON fm.fpo.id = oi.aggregation.fpo.id
            WHERE oi.order.id = :orderId
              AND fm.roleAccount.id = :roleAccountId
              AND fm.membershipStatus = :membershipStatus
            """)
    List<OrderItem> findByOrderIdAndFpoMemberRoleAccountId(
            @Param("orderId") Long orderId,
            @Param("roleAccountId") Long roleAccountId,
            @Param("membershipStatus") MembershipStatus membershipStatus
    );
}
