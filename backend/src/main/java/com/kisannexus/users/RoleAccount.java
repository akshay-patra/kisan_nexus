package com.kisannexus.users;

// Commented by agent, reason: Removed unused IdentityStatus import
// import com.kisannexus.common.enums.IdentityStatus;
// End commented by agent
import jakarta.persistence.*;

import java.time.Instant;

/**
 * Represents a single role account explicitly activated under a User identity.
 */
@Entity
@Table(
    name = "role_accounts",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_role_accounts_user_role",
            columnNames = {"user_id", "role"}
        )
    },
    indexes = {
        @Index(name = "idx_role_accounts_user_id", columnList = "user_id"),
        @Index(name = "idx_role_accounts_user_status", columnList = "user_id, role_status")
    }
)
public class RoleAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private com.kisannexus.common.enums.UserRole role;

    @Enumerated(EnumType.STRING)
    @Column(name = "role_status", nullable = false, length = 20)
    private com.kisannexus.common.enums.RoleStatus roleStatus = com.kisannexus.common.enums.RoleStatus.ACTIVE;

    @Column(length = 255)
    private String email;

    @Column(name = "email_verified", nullable = false)
    private Boolean emailVerified = false;

    @Column(name = "profile_completed", nullable = false)
    private Boolean profileCompleted = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public RoleAccount() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (roleStatus == null) {
            roleStatus = com.kisannexus.common.enums.RoleStatus.ACTIVE;
        }
        if (emailVerified == null) {
            emailVerified = false;
        }
        if (profileCompleted == null) {
            profileCompleted = false;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public com.kisannexus.common.enums.UserRole getRole() {
        return role;
    }

    public void setRole(com.kisannexus.common.enums.UserRole role) {
        this.role = role;
    }

    public com.kisannexus.common.enums.RoleStatus getRoleStatus() {
        return roleStatus;
    }

    public void setRoleStatus(com.kisannexus.common.enums.RoleStatus roleStatus) {
        this.roleStatus = roleStatus;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Boolean getEmailVerified() {
        return emailVerified;
    }

    public void setEmailVerified(Boolean emailVerified) {
        this.emailVerified = emailVerified;
    }

    public Boolean getProfileCompleted() {
        return profileCompleted;
    }

    public void setProfileCompleted(Boolean profileCompleted) {
        this.profileCompleted = profileCompleted;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
