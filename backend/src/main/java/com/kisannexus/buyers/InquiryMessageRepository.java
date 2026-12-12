package com.kisannexus.buyers;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface InquiryMessageRepository extends JpaRepository<InquiryMessage, Long> {

    @Query("""
        SELECT m
        FROM InquiryMessage m
        JOIN FETCH m.senderUser u
        WHERE m.inquiry.id = :inquiryId
        ORDER BY m.createdAt ASC
        """)
    List<InquiryMessage> findByInquiryIdWithSenderOrderByCreatedAtAsc(@Param("inquiryId") Long inquiryId);
}
