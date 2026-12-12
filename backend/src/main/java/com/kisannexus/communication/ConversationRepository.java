package com.kisannexus.communication;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {
    List<Conversation> findByFarmerIdOrderByUpdatedAtDesc(Long farmerId);
    List<Conversation> findByBuyerIdOrderByUpdatedAtDesc(Long buyerId);
    Optional<Conversation> findByFarmerIdAndBuyerId(Long farmerId, Long buyerId);
}
