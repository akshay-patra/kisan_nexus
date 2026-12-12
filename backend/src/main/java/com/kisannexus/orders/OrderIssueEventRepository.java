package com.kisannexus.orders;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface OrderIssueEventRepository extends JpaRepository<OrderIssueEvent, Long> {

    @Query("""
        SELECT e
        FROM OrderIssueEvent e
        LEFT JOIN FETCH e.actorUser u
        WHERE e.issue.id = :issueId
        ORDER BY e.createdAt ASC
        """)
    List<OrderIssueEvent> findByIssueIdWithActorOrderByCreatedAtAsc(@Param("issueId") Long issueId);
}
