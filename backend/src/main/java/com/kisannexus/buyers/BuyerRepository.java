package com.kisannexus.buyers;

import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.enums.RoleStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BuyerRepository extends JpaRepository<Buyer, Long> {

    Optional<Buyer> findByRoleAccountId(Long roleAccountId);

    Optional<Buyer> findByRoleAccountUserId(Long userId);

    Optional<Buyer> findByRoleAccountIdAndRoleAccountUserIdAndRoleAccountRoleStatus(
            Long roleAccountId,
            Long userId,
            RoleStatus roleStatus
    );

    @Query("""
        SELECT b
        FROM Buyer b
        JOIN FETCH b.roleAccount ra
        JOIN FETCH ra.user u
        WHERE b.profilePublic = true
          AND ra.roleStatus = :roleStatus
          AND u.identityStatus = :identityStatus
        ORDER BY b.createdAt DESC
        """)
    List<Buyer> findDiscoverableBuyers(
            @Param("roleStatus") RoleStatus roleStatus,
            @Param("identityStatus") IdentityStatus identityStatus
    );
}