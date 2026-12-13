package com.kisannexus.verification;

import com.kisannexus.common.enums.VerificationStatus;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VerificationDocumentRepository extends JpaRepository<VerificationDocument, Long> {

    List<VerificationDocument> findByFarmerId(Long farmerId);

    List<VerificationDocument> findByFarmerIdOrderByUploadedAtDesc(Long farmerId);

    Optional<VerificationDocument> findByIdAndFarmerId(Long id, Long farmerId);

    List<VerificationDocument> findByBuyerId(Long buyerId);

    List<VerificationDocument> findByBuyerIdOrderByUploadedAtDesc(Long buyerId);

    Optional<VerificationDocument> findByIdAndBuyerId(Long id, Long buyerId);

    List<VerificationDocument> findByFpoId(Long fpoId);

    List<VerificationDocument> findByReviewStatus(VerificationStatus status);
}
