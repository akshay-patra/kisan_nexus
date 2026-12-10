package com.kisannexus.fpos;

import com.kisannexus.common.enums.FpoMembershipRole;
import com.kisannexus.common.enums.MembershipStatus;
import com.kisannexus.users.RoleAccount;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
    name = "fpo_members",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_fpo_role_account",
            columnNames = {"fpo_id", "role_account_id"}
        )
    },
    indexes = {
        @Index(name = "idx_fpo_members_fpo_id", columnList = "fpo_id"),
        @Index(name = "idx_fpo_members_role_account_id", columnList = "role_account_id")
    }
)
public class FpoMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "fpo_id", nullable = false)
    private Fpo fpo;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "role_account_id", nullable = false)
    private RoleAccount roleAccount;

    @Enumerated(EnumType.STRING)
    @Column(name = "membership_role", nullable = false, length = 20)
    private FpoMembershipRole membershipRole = FpoMembershipRole.MEMBER;

    @Enumerated(EnumType.STRING)
    @Column(name = "membership_status", nullable = false, length = 20)
    private MembershipStatus membershipStatus = MembershipStatus.ACTIVE;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private Instant joinedAt;

    @Column(name = "left_at")
    private Instant leftAt;

    public FpoMember() {
    }

    @PrePersist
    protected void onCreate() {
        if (joinedAt == null) {
            joinedAt = Instant.now();
        }
        if (membershipRole == null) {
            membershipRole = FpoMembershipRole.MEMBER;
        }
        if (membershipStatus == null) {
            membershipStatus = MembershipStatus.ACTIVE;
        }
    }

    public Long getId() {
        return id;
    }

    public Fpo getFpo() {
        return fpo;
    }

    public void setFpo(Fpo fpo) {
        this.fpo = fpo;
    }

    public RoleAccount getRoleAccount() {
        return roleAccount;
    }

    public void setRoleAccount(RoleAccount roleAccount) {
        this.roleAccount = roleAccount;
    }

    public FpoMembershipRole getMembershipRole() {
        return membershipRole;
    }

    public void setMembershipRole(FpoMembershipRole membershipRole) {
        this.membershipRole = membershipRole;
    }

    public MembershipStatus getMembershipStatus() {
        return membershipStatus;
    }

    public void setMembershipStatus(MembershipStatus membershipStatus) {
        this.membershipStatus = membershipStatus;
    }

    public Instant getJoinedAt() {
        return joinedAt;
    }

    public void setJoinedAt(Instant joinedAt) {
        this.joinedAt = joinedAt;
    }

    public Instant getLeftAt() {
        return leftAt;
    }

    public void setLeftAt(Instant leftAt) {
        this.leftAt = leftAt;
    }
}