package com.kisannexus.fpos;

import com.kisannexus.common.enums.MembershipStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FpoMemberRepository extends JpaRepository<FpoMember, Long> {

    List<FpoMember> findByFpoId(Long fpoId);

    List<FpoMember> findByRoleAccountId(Long roleAccountId);

    Optional<FpoMember> findByFpoIdAndRoleAccountId(Long fpoId, Long roleAccountId);

    List<FpoMember> findByFpoIdAndMembershipStatus(Long fpoId, MembershipStatus membershipStatus);
}