package com.kisannexus.communication;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ConversationMessageRepository extends JpaRepository<ConversationMessage, Long> {
    List<ConversationMessage> findByConversationIdOrderByCreatedAtAsc(Long conversationId);
    Optional<ConversationMessage> findByIdempotencyKey(String idempotencyKey);
    long countByConversationIdAndReadAtIsNullAndSenderUserIdNot(Long conversationId, Long userId);
}
