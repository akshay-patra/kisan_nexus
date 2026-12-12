package com.kisannexus.finance;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
    List<Invoice> findByFarmerIdOrderByIssuedAtDesc(Long farmerId);
    List<Invoice> findByBuyerIdOrderByIssuedAtDesc(Long buyerId);
    Optional<Invoice> findByOrderIdAndDocumentType(Long orderId, String documentType);
    Optional<Invoice> findByIdAndFarmerId(Long id, Long farmerId);
}
