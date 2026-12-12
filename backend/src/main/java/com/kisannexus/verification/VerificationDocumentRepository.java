package com.kisannexus.verification;

import com.kisannexus.common.enums.VerificationStatus;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VerificationDocumentRepository extends JpaRepository<VerificationDocument, Long> {

    List<VerificationDocument> findByFarmerId(Long farmerId);

    List<VerificationDocument> findByBuyerId(Long buyerId);

    List<VerificationDocument> findByFpoId(Long fpoId);

    List<VerificationDocument> findByReviewStatus(VerificationStatus status);
}
