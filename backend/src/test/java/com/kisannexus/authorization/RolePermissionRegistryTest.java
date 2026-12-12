package com.kisannexus.authorization;

import com.kisannexus.common.enums.UserRole;
import org.junit.jupiter.api.Test;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class RolePermissionRegistryTest {

    private final RolePermissionRegistry registry = new RolePermissionRegistry();

    @Test
    void farmerReceivesOnlyFarmerPermissionsAndZeroAdminOrBuyerWritePermissions() {
        Set<String> auth = registry.resolveAuthorities(UserRole.FARMER.name());
        assertTrue(auth.contains("ROLE_FARMER"));
        assertTrue(auth.contains(PermissionConstants.SUPPLY_CREATE));
        assertTrue(auth.contains(PermissionConstants.SUPPLY_UPDATE_OWN));
        assertTrue(auth.contains(PermissionConstants.ORDER_STATUS_FARMER));

        assertFalse(auth.contains("*"));
        assertFalse(auth.contains("ROLE_ADMIN"));
        assertFalse(auth.contains(PermissionConstants.ADMIN_USERS_MANAGE));
        assertFalse(auth.contains(PermissionConstants.REQUIREMENT_CREATE));
        assertFalse(auth.contains(PermissionConstants.ORDER_CREATE));
    }

    @Test
    void buyerReceivesOnlyBuyerPermissionsAndZeroSupplyOrAdminPermissions() {
        Set<String> auth = registry.resolveAuthorities(UserRole.BUYER.name());
        assertTrue(auth.contains("ROLE_BUYER"));
        assertTrue(auth.contains(PermissionConstants.REQUIREMENT_CREATE));
        assertTrue(auth.contains(PermissionConstants.ORDER_CREATE));
        assertTrue(auth.contains(PermissionConstants.ORDER_CANCEL_OWN));

        assertFalse(auth.contains("*"));
        assertFalse(auth.contains(PermissionConstants.SUPPLY_CREATE));
        assertFalse(auth.contains(PermissionConstants.SUPPLY_UPDATE_OWN));
        assertFalse(auth.contains(PermissionConstants.ORDER_STATUS_FARMER));
        assertFalse(auth.contains(PermissionConstants.ADMIN_DASHBOARD_READ));
    }

    @Test
    void fpoReceivesOnlyFpoPermissionsAndZeroAdminPermissions() {
        Set<String> auth = registry.resolveAuthorities(UserRole.FPO.name());
        assertTrue(auth.contains("ROLE_FPO"));
        assertTrue(auth.contains(PermissionConstants.AGGREGATION_CREATE));
        assertTrue(auth.contains(PermissionConstants.FPO_PROFILE_UPDATE));

        assertFalse(auth.contains("*"));
        assertFalse(auth.contains(PermissionConstants.ADMIN_USERS_MANAGE));
        assertFalse(auth.contains(PermissionConstants.SUPPLY_DELETE_OWN));
    }

    @Test
    void adminReceivesExplicitAdminAuthoritiesWithoutWildcard() {
        Set<String> auth = registry.resolveAuthorities(UserRole.ADMIN.name());
        assertTrue(auth.contains("ROLE_ADMIN"));
        assertTrue(auth.contains(PermissionConstants.ADMIN_DASHBOARD_READ));
        assertTrue(auth.contains(PermissionConstants.ADMIN_USERS_MANAGE));
        assertTrue(auth.contains(PermissionConstants.ADMIN_ORDERS_MANAGE));
        assertFalse(auth.contains("*"));
    }

    @Test
    void unknownOrBlankRoleResolvesEmptySet() {
        assertTrue(registry.resolveAuthorities(null).isEmpty());
        assertTrue(registry.resolveAuthorities(" ").isEmpty());
        assertTrue(registry.resolveAuthorities("SUPERUSER").isEmpty());
    }
}
