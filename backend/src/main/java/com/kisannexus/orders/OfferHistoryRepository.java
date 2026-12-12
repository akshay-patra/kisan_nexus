package com.kisannexus.orders;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface OfferHistoryRepository extends JpaRepository<OfferHistory, Long> {

    @Query("""
        SELECT h
        FROM OfferHistory h
        LEFT JOIN FETCH h.actorUser u
        WHERE h.offer.id = :offerId
        ORDER BY h.createdAt ASC
        """)
    List<OfferHistory> findByOfferIdWithActorOrderByCreatedAtAsc(@Param("offerId") Long offerId);
}
