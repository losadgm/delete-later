package ips103.app.service.auth.permission;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.User.Role;

/**
 * Unit tests of the permissions granted by each role.
 */
class RoleGrantsTest {

    @Test
    void grantsEveryRoleWhatTheRoleBelowItDoes() {
        assertTrue(RoleGrants.of(Role.OPERATOR).containsAll(RoleGrants.of(Role.MEMBER)));
        assertTrue(RoleGrants.of(Role.ADMIN).containsAll(RoleGrants.of(Role.OPERATOR)));
    }

    @Test
    void grantsTheAdministratorEveryReleasedPermission() {
        Set<Permission> every = EnumSet.allOf(Permission.class);
        every.removeAll(EnumSet.of(Permission.CANCEL_BOOKING, Permission.CHANGE_ATTENDEES));
        assertEquals(every, RoleGrants.of(Role.ADMIN),
                "booking changes are not enabled yet");
    }

    @Test
    void keepsTheManagementOfEmployeesTeamsAndPtoForTheAdministrator() {
        for (Permission permission : EnumSet.of(Permission.CREATE_EMPLOYEE, Permission.EDIT_EMPLOYEE,
                Permission.DELETE_EMPLOYEE, Permission.VIEW_EMPLOYEES, Permission.CREATE_WORK_TEAM,
                Permission.VIEW_STAFF_ALLOCATION, Permission.VIEW_ALL_TIME_OFF, Permission.DECIDE_TIME_OFF,
                Permission.MANAGE_RECEIPTS, Permission.VIEW_STAFF_AVAILABILITY, Permission.VIEW_CLUB_DASHBOARD,
                Permission.MANAGE_PERSONAL_DATA))
            assertFalse(RoleGrants.grants(Role.OPERATOR, permission), permission + " is for the administrator");
    }

    @Test
    void grantsAMemberFacilityBookingsPassesOwnCoursesAndTheRightsOverTheirData() {
        assertEquals(EnumSet.of(Permission.BOOK_FACILITY, Permission.VIEW_OWN_BOOKINGS, Permission.VIEW_FACILITY_MAP,
                Permission.PURCHASE_PASSES, Permission.VIEW_OWN_PASSES,
                Permission.VIEW_MEMBER_COURSES, Permission.MANAGE_OWN_COURSE_ENROLLMENTS, Permission.VIEW_OWN_DATA,
                Permission.REQUEST_ERASURE, Permission.RECTIFY_OWN_DATA, Permission.EXPORT_OWN_DATA,
                Permission.OBJECT_OWN_DATA),
                RoleGrants.of(Role.MEMBER),
                "cancelling and changing attendees are switched off this sprint");
    }

    @Test
    void showsTheTicketsOnTheMapToTheStaffOnly() {
        assertFalse(RoleGrants.grants(Role.MEMBER, Permission.VIEW_FACILITY_TICKETS), "tickets are not for members");
        assertTrue(RoleGrants.grants(Role.OPERATOR, Permission.VIEW_FACILITY_TICKETS));
    }
}
