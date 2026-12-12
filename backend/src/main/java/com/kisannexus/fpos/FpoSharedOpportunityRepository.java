package com.kisannexus.fpos;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface FpoSharedOpportunityRepository extends JpaRepository<FpoSharedOpportunity, Long> {
    List<FpoSharedOpportunity> findByOwnerFpoIdAndActiveTrueOrderByCreatedAtDesc(Long ownerFpoId);
}
