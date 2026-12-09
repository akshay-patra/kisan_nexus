package com.kisannexus.fpos;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FpoRepository extends JpaRepository<Fpo, Long> {

    Optional<Fpo> findByRegistrationNumber(String registrationNumber);

    boolean existsByRegistrationNumber(String registrationNumber);
}