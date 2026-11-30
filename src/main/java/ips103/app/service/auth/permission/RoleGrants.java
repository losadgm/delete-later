package ips103.app.service.auth.permission;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import ips103.app.domain.entity.User.Role;

/**
 * Permissions each role grants. Every role grants what the role below it does:
 * a member, then an operator, then an administrator.
 */
public final class RoleGrants {
    private static final Map<Role, Set<Permission>> GRANTS = grants();

    private RoleGrants() {
    }

    /**
     * Returns the permissions a role grants.
     *
     * @param role role held by an account.
     * @return the permissions of the role, including those of the roles below it.
     */
    public static Set<Permission> of(Role role) {
        assert role != null : "the role cannot be null";
        return GRANTS.get(role);
    }

    /**
     * Returns whether a role grants a permission.
     *
     * @param role       role held by an account.
     * @param permission permission to check.
     * @return {@code true} if the role or a role below it grants the permission.
     */
    public static boolean grants(Role role, Permission permission) {
        assert permission != null : "the permission cannot be null";
        return of(role).contains(permission);
    }

    private static Map<Role, Set<Permission>> grants() {
        // CANCEL_BOOKING and CHANGE_ATTENDEES are not granted this sprint: the club does
        // not offer them yet. Adding them back here turns them on, buttons included.
        Set<Permission> member = EnumSet.of(Permission.BOOK_FACILITY, Permission.VIEW_OWN_BOOKINGS,
                Permission.VIEW_FACILITY_MAP, Permission.PURCHASE_PASSES, Permission.VIEW_OWN_PASSES,
                Permission.VIEW_MEMBER_COURSES, Permission.MANAGE_OWN_COURSE_ENROLLMENTS, Permission.VIEW_OWN_DATA,
                Permission.REQUEST_ERASURE, Permission.RECTIFY_OWN_DATA, Permission.EXPORT_OWN_DATA,
                Permission.OBJECT_OWN_DATA);

        Set<Permission> operator = union(member, EnumSet.of(Permission.LIST_ACTIVE_EMPLOYEES,
                Permission.VIEW_OWN_EMPLOYEE, Permission.VIEW_OWN_TIME_OFF, Permission.REQUEST_TIME_OFF,
                Permission.CANCEL_TIME_OFF, Permission.LIST_FACILITIES, Permission.OPEN_TICKET,
                Permission.VIEW_OWN_TICKETS, Permission.COMMENT_TICKET, Permission.RESOLVE_TICKET,
                Permission.VIEW_FACILITY_TICKETS, Permission.MONITOR_POOL));

        Set<Permission> admin = union(operator, EnumSet.of(Permission.CREATE_EMPLOYEE, Permission.EDIT_EMPLOYEE,
                Permission.DELETE_EMPLOYEE, Permission.VIEW_EMPLOYEES, Permission.CREATE_WORK_TEAM,
                Permission.VIEW_STAFF_ALLOCATION, Permission.VIEW_ALL_TIME_OFF, Permission.DECIDE_TIME_OFF,
                Permission.MANAGE_RECEIPTS, Permission.VIEW_STAFF_AVAILABILITY, Permission.CREATE_COURSE,
                Permission.MANAGE_TICKETS, Permission.VIEW_CLUB_DASHBOARD, Permission.MANAGE_PERSONAL_DATA));

        Map<Role, Set<Permission>> grants = new EnumMap<>(Role.class);
        grants.put(Role.MEMBER, Collections.unmodifiableSet(member));
        grants.put(Role.OPERATOR, Collections.unmodifiableSet(operator));
        grants.put(Role.ADMIN, Collections.unmodifiableSet(admin));
        return Collections.unmodifiableMap(grants);
    }

    private static Set<Permission> union(Set<Permission> below, Set<Permission> own) {
        Set<Permission> all = EnumSet.copyOf(own);
        all.addAll(below);
        return all;
    }
}
