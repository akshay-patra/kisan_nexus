package com.kisannexus.users;

import com.kisannexus.common.enums.RoleStatus;
import com.kisannexus.common.enums.UserRole;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RoleAccountRepository extends JpaRepository<RoleAccount, Long> {

    Optional<RoleAccount> findByUserIdAndRole(Long userId, UserRole role);

    List<RoleAccount> findByUserId(Long userId);

    List<RoleAccount> findByUserIdAndRoleStatus(Long userId, RoleStatus roleStatus);

    boolean existsByUserIdAndRole(Long userId, UserRole role);

    Optional<RoleAccount> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    @Query("""
            SELECT ra
            FROM RoleAccount ra
            JOIN FETCH ra.user
            WHERE ra.id = :roleAccountId
              AND ra.user.id = :userId
            """)
    Optional<RoleAccount> findByIdAndUserIdWithUser(
            @Param("roleAccountId") Long roleAccountId,
            @Param("userId") Long userId
    );
}
