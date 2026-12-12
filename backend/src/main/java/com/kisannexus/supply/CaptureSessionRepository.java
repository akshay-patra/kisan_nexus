package com.kisannexus.supply;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CaptureSessionRepository extends JpaRepository<CaptureSession, Long> {

    Optional<CaptureSession> findBySessionTokenAndFarmerId(String sessionToken, Long farmerId);

    List<CaptureSession> findBySupplyListingIdOrderByCreatedAtDesc(Long supplyListingId);
}
