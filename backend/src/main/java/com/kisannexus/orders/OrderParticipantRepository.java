package com.kisannexus.orders;

import com.kisannexus.common.enums.OrderParticipantType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrderParticipantRepository extends JpaRepository<OrderParticipant, Long> {

    List<OrderParticipant> findByOrderId(Long orderId);

    List<OrderParticipant> findByParticipantTypeAndParticipantId(
            OrderParticipantType participantType,
            Long participantId
    );
}
