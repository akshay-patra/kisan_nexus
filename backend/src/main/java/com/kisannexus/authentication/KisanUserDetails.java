package com.kisannexus.authentication;

import com.kisannexus.common.enums.IdentityStatus;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * Spring Security UserDetails adapter for Kisan Nexus User identities.
 */
public class KisanUserDetails implements UserDetails {

    private final Long userId;
    private final String username;
    private final String passwordHash;
    private final IdentityStatus identityStatus;

    public KisanUserDetails(
            Long userId,
            String username,
            String passwordHash,
            IdentityStatus identityStatus
    ) {
        this.userId = userId;
        this.username = username;
        this.passwordHash = passwordHash;
        this.identityStatus = identityStatus;
    }

    public Long getUserId() {
        return userId;
    }

    public IdentityStatus getIdentityStatus() {
        return identityStatus;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of();
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return identityStatus != IdentityStatus.DEACTIVATED;
    }

    @Override
    public boolean isAccountNonLocked() {
        return identityStatus != IdentityStatus.SUSPENDED;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return identityStatus == IdentityStatus.ACTIVE;
    }
}
