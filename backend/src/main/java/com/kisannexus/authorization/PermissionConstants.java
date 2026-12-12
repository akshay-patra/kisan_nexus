package com.kisannexus.authorization;

public final class PermissionConstants {

    private PermissionConstants() {
    }

    // Farmer permissions
    public static final String FARMER_PROFILE_READ = "farmer:profile:read";
    public static final String FARMER_PROFILE_UPDATE = "farmer:profile:update";
    public static final String SUPPLY_CREATE = "supply:create";
    public static final String SUPPLY_READ_OWN = "supply:read:own";
    public static final String SUPPLY_UPDATE_OWN = "supply:update:own";
    public static final String SUPPLY_DELETE_OWN = "supply:delete:own";
    public static final String AGGREGATION_CONTRIBUTE = "aggregation:contribute";
    public static final String ORDER_STATUS_FARMER = "order:status:farmer";

    // Buyer permissions
    public static final String BUYER_PROFILE_READ = "buyer:profile:read";
    public static final String BUYER_PROFILE_UPDATE = "buyer:profile:update";
    public static final String REQUIREMENT_CREATE = "requirement:create";
    public static final String REQUIREMENT_READ_OWN = "requirement:read:own";
    public static final String REQUIREMENT_UPDATE_OWN = "requirement:update:own";
    public static final String REQUIREMENT_DELETE_OWN = "requirement:delete:own";
    public static final String ORDER_CREATE = "order:create";
    public static final String ORDER_CANCEL_OWN = "order:cancel:own";

    // FPO permissions
    public static final String FPO_PROFILE_READ = "fpo:profile:read";
    public static final String FPO_PROFILE_UPDATE = "fpo:profile:update";
    public static final String FPO_MEMBER_READ = "fpo:member:read";
    public static final String FPO_MEMBER_MANAGE = "fpo:member:manage";
    public static final String AGGREGATION_CREATE = "aggregation:create";
    public static final String AGGREGATION_READ_OWN = "aggregation:read:own";
    public static final String AGGREGATION_UPDATE_OWN = "aggregation:update:own";
    public static final String AGGREGATION_MANAGE = "aggregation:manage";
    public static final String SUPPLY_READ_MEMBER = "supply:read:member";
    public static final String ORDER_STATUS_FPO = "order:status:fpo";

    // Shared participant permissions (still scoped strictly by resource ownership)
    public static final String MARKETPLACE_BROWSE = "marketplace:browse";
    public static final String ORDER_READ_OWN = "order:read:own";

    // Admin permissions (never granted to FARMER, BUYER, or FPO)
    public static final String ADMIN_DASHBOARD_READ = "admin:dashboard:read";
    public static final String ADMIN_USERS_READ = "admin:users:read";
    public static final String ADMIN_USERS_MANAGE = "admin:users:manage";
    public static final String ADMIN_ROLES_MANAGE = "admin:roles:manage";
    public static final String ADMIN_SUPPLY_READ = "admin:supply:read";
    public static final String ADMIN_SUPPLY_MODERATE = "admin:supply:moderate";
    public static final String ADMIN_REQUIREMENT_READ = "admin:requirement:read";
    public static final String ADMIN_ORDERS_READ = "admin:orders:read";
    public static final String ADMIN_ORDERS_MANAGE = "admin:orders:manage";
    public static final String ADMIN_AUDIT_READ = "admin:audit:read";
    public static final String ADMIN_SYSTEM_MANAGE = "admin:system:manage";
}
