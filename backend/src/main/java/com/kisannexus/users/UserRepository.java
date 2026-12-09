package com.kisannexus.users;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByMobileNumber(String mobileNumber);
// Commented by agent, reason: Moved email lookup methods to RoleAccountRepository because email is role-specific
//     Optional<User> findByEmail(String email);
// 
//     boolean existsByMobileNumber(String mobileNumber);
//     boolean existsByEmail(String email);
// End commented by agent

    boolean existsByMobileNumber(String mobileNumber);
}