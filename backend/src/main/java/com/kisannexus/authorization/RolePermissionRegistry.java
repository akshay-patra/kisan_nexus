package com.kisannexus.authorization;

import com.kisannexus.common.enums.UserRole;
import com.kisannexus.security.AuthorityResolver;

import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Authoritative least-privilege mapping between UserRole and backendGrantedAuthorities.
 * Never grants wildcard (*) permissions or cross-role administrative privileges.
 */
@Component
public class RolePermissionRegistry implements AuthorityResolver {

    private static final Map<UserRole, Set<String>> ROLE_PERMISSIONS = buildPermissions();

    private static Map<UserRole, Set<String>> buildPermissions() {
        Map<UserRole, Set<String>> map = new EnumMap<>(UserRole.class);

        map.put(UserRole.FARMER, Set.of(
                PermissionConstants.FARMER_PROFILE_READ,
                PermissionConstants.FARMER_PROFILE_UPDATE,
                PermissionConstants.SUPPLY_CREATE,
                PermissionConstants.SUPPLY_READ_OWN,
                PermissionConstants.SUPPLY_UPDATE_OWN,
                PermissionConstants.SUPPLY_DELETE_OWN,
                PermissionConstants.MARKETPLACE_BROWSE,
                PermissionConstants.AGGREGATION_CONTRIBUTE,
                PermissionConstants.ORDER_READ_OWN,
                PermissionConstants.ORDER_STATUS_FARMER
        ));

        map.put(UserRole.BUYER, Set.of(
                PermissionConstants.BUYER_PROFILE_READ,
                PermissionConstants.BUYER_PROFILE_UPDATE,
                PermissionConstants.MARKETPLACE_BROWSE,
                PermissionConstants.REQUIREMENT_CREATE,
                PermissionConstants.REQUIREMENT_READ_OWN,
                PermissionConstants.REQUIREMENT_UPDATE_OWN,
                PermissionConstants.REQUIREMENT_DELETE_OWN,
                PermissionConstants.ORDER_CREATE,
                PermissionConstants.ORDER_READ_OWN,
                PermissionConstants.ORDER_CANCEL_OWN
        ));

        map.put(UserRole.FPO, Set.of(
                PermissionConstants.FPO_PROFILE_READ,
                PermissionConstants.FPO_PROFILE_UPDATE,
                PermissionConstants.FPO_MEMBER_READ,
                PermissionConstants.FPO_MEMBER_MANAGE,
                PermissionConstants.MARKETPLACE_BROWSE,
                PermissionConstants.SUPPLY_READ_MEMBER,
                PermissionConstants.AGGREGATION_CREATE,
                PermissionConstants.AGGREGATION_READ_OWN,
                PermissionConstants.AGGREGATION_UPDATE_OWN,
                PermissionConstants.AGGREGATION_MANAGE,
                PermissionConstants.ORDER_READ_OWN,
                PermissionConstants.ORDER_STATUS_FPO
        ));

        map.put(UserRole.ADMIN, Set.of(
                PermissionConstants.ADMIN_DASHBOARD_READ,
                PermissionConstants.ADMIN_USERS_READ,
                PermissionConstants.ADMIN_USERS_MANAGE,
                PermissionConstants.ADMIN_ROLES_MANAGE,
                PermissionConstants.ADMIN_SUPPLY_READ,
                PermissionConstants.ADMIN_SUPPLY_MODERATE,
                PermissionConstants.ADMIN_REQUIREMENT_READ,
                PermissionConstants.ADMIN_ORDERS_READ,
                PermissionConstants.ADMIN_ORDERS_MANAGE,
                PermissionConstants.ADMIN_AUDIT_READ,
                PermissionConstants.ADMIN_SYSTEM_MANAGE
        ));

        return map;
    }

    public Set<String> permissionsFor(UserRole role) {
        if (role == null) {
            return Set.of();
        }
        return ROLE_PERMISSIONS.getOrDefault(role, Set.of());
    }

    @Override
    public Set<String> resolveAuthorities(String activeRole) {
        if (activeRole == null || activeRole.isBlank()) {
            return Set.of();
        }
        UserRole role;
        try {
            role = UserRole.valueOf(activeRole.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return Set.of();
        }
        Set<String> resolved = new LinkedHashSet<>();
        resolved.add("ROLE_" + role.name());
        resolved.addAll(permissionsFor(role));
        return Set.copyOf(resolved);
    }
}
