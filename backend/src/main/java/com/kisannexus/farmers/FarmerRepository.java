package com.kisannexus.farmers;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface FarmerRepository extends JpaRepository<Farmer, Long> {

// Commented by agent, reason: Farmer profile now links to RoleAccount instead of User directly
//     Optional<Farmer> findByUserId(Long userId);
// End commented by agent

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
}