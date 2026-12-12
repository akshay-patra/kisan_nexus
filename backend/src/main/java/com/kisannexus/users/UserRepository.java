package com.kisannexus.users;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByMobileNumber(String mobileNumber);

    boolean existsByMobileNumber(String mobileNumber);

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE User u
            SET u.passwordHash = :passwordHash,
                u.tokenVersion = u.tokenVersion + 1,
                u.updatedAt = :now
            WHERE u.id = :userId
            """)
    int updatePasswordAndIncrementTokenVersion(
            @Param("userId") Long userId,
            @Param("passwordHash") String passwordHash,
            @Param("now") Instant now
    );
}