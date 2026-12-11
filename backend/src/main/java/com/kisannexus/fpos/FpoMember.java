package com.kisannexus.fpos;

// Commented by agent, reason: FpoMember now links Fpo to RoleAccount with membershipRole, membershipStatus, joinedAt, and leftAt instead of Farmer only
// import com.kisannexus.farmers.Farmer;
// import jakarta.persistence.*;
// 
// @Entity
// @Table(
//     name = "fpo_members",
//     uniqueConstraints = {
//         @UniqueConstraint(
//             name = "uk_fpo_farmer",
//             columnNames = {"fpo_id", "farmer_id"}
//         )
//     }
// )
// End commented by agent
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

// Commented by agent, reason: Replaced farmer FK and boolean active with roleAccount FK, membershipRole, membershipStatus, joinedAt, and leftAt
//     @ManyToOne(optional = false)
//     @JoinColumn(name = "farmer_id", nullable = false)
//     private Farmer farmer;
// 
//     @Column(nullable = false)
//     private Boolean active = true;
// End commented by agent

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

// Commented by agent, reason: Replaced Farmer and active getters/setters with RoleAccount, membershipRole, membershipStatus, joinedAt, and leftAt
//     public Farmer getFarmer() {
//         return farmer;
//     }
// 
//     public void setFarmer(Farmer farmer) {
//         this.farmer = farmer;
//     }
// 
//     public Boolean getActive() {
//         return active;
//     }
// 
//     public void setActive(Boolean active) {
//         this.active = active;
//     }
// End commented by agent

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