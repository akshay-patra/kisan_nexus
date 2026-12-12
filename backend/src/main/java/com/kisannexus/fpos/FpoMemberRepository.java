package com.kisannexus.fpos;

import com.kisannexus.common.enums.MembershipStatus;
import com.kisannexus.common.enums.RoleStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FpoMemberRepository extends JpaRepository<FpoMember, Long> {

    List<FpoMember> findByFpoId(Long fpoId);

    List<FpoMember> findByRoleAccountId(Long roleAccountId);

    Optional<FpoMember> findByFpoIdAndRoleAccountId(Long fpoId, Long roleAccountId);

    List<FpoMember> findByFpoIdAndMembershipStatus(Long fpoId, MembershipStatus membershipStatus);

    @Query("""
            SELECT fm
            FROM FpoMember fm
            JOIN FETCH fm.fpo
            WHERE fm.fpo.id = :fpoId
              AND fm.roleAccount.id = :roleAccountId
              AND fm.roleAccount.user.id = :userId
              AND fm.membershipStatus = :membershipStatus
              AND fm.roleAccount.roleStatus = :roleStatus
            """)
    Optional<FpoMember> findActiveMembership(
            @Param("fpoId") Long fpoId,
            @Param("roleAccountId") Long roleAccountId,
            @Param("userId") Long userId,
            @Param("membershipStatus") MembershipStatus membershipStatus,
            @Param("roleStatus") RoleStatus roleStatus
    );

    @Query("""
            SELECT fm
            FROM FpoMember fm
            JOIN FETCH fm.fpo
            WHERE fm.roleAccount.id = :roleAccountId
              AND fm.roleAccount.user.id = :userId
              AND fm.membershipStatus = :membershipStatus
              AND fm.roleAccount.roleStatus = :roleStatus
            """)
    List<FpoMember> findActiveMembershipsByRoleAccount(
            @Param("roleAccountId") Long roleAccountId,
            @Param("userId") Long userId,
            @Param("membershipStatus") MembershipStatus membershipStatus,
            @Param("roleStatus") RoleStatus roleStatus
    );

    boolean existsByFpoIdAndRoleAccountIdAndMembershipStatus(
            Long fpoId,
            Long roleAccountId,
            MembershipStatus membershipStatus
    );
}