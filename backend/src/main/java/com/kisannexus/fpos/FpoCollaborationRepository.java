package com.kisannexus.fpos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface FpoCollaborationRepository extends JpaRepository<FpoCollaboration, Long> {
    @Query("SELECT c FROM FpoCollaboration c WHERE c.requesterFpo.id = :fpoId OR c.partnerFpo.id = :fpoId ORDER BY c.updatedAt DESC")
    List<FpoCollaboration> findForFpo(@Param("fpoId") Long fpoId);

    @Query("""
            SELECT c FROM FpoCollaboration c
            WHERE ((c.requesterFpo.id = :a AND c.partnerFpo.id = :b)
                OR (c.requesterFpo.id = :b AND c.partnerFpo.id = :a))
              AND c.status = 'ACTIVE'
            """)
    List<FpoCollaboration> findActiveBetween(@Param("a") Long fpoA, @Param("b") Long fpoB);
}
