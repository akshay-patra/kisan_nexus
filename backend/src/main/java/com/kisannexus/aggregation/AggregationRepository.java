package com.kisannexus.aggregation;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AggregationRepository extends JpaRepository<Aggregation, Long> {

    List<Aggregation> findByFpoId(Long fpoId);

    List<Aggregation> findByProductId(Long productId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Aggregation a WHERE a.id = :id")
    Optional<Aggregation> findByIdForUpdate(@Param("id") Long id);
}
