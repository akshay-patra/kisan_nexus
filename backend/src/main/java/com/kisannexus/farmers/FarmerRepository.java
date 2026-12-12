package com.kisannexus.farmers;

import com.kisannexus.common.enums.RoleStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface FarmerRepository extends JpaRepository<Farmer, Long> {

    Optional<Farmer> findByRoleAccountId(Long roleAccountId);

    Optional<Farmer> findByRoleAccountUserId(Long userId);

    @Query("""
        SELECT f
        FROM Farmer f
        JOIN FETCH f.roleAccount ra
        JOIN FETCH ra.user u
        WHERE u.id = :userId
        """)
    Optional<Farmer> findWithIdentityByUserId(@Param("userId") Long userId);

    Optional<Farmer> findByRoleAccountIdAndRoleAccountUserIdAndRoleAccountRoleStatus(
            Long roleAccountId,
            Long userId,
            RoleStatus roleStatus
    );
}