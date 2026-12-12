package com.kisannexus.aggregation;

import com.kisannexus.common.enums.MembershipStatus;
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

    @Query("""
            SELECT COUNT(a) > 0
            FROM Aggregation a
            JOIN com.kisannexus.fpos.FpoMember fm
              ON fm.fpo.id = a.fpo.id
            WHERE a.id = :aggregationId
              AND fm.roleAccount.id = :roleAccountId
              AND fm.membershipStatus = :membershipStatus
            """)
    boolean existsActiveFpoMemberAccess(
            @Param("aggregationId") Long aggregationId,
            @Param("roleAccountId") Long roleAccountId,
            @Param("membershipStatus") MembershipStatus membershipStatus
    );
}
