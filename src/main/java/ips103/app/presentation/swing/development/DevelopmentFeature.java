package ips103.app.presentation.swing.development;

import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.auth.permission.Permission;

/**
 * Features of the application that the development hub can launch, each one
 * with the permission its window needs to open.
 */
public enum DevelopmentFeature {
    EMPLOYEE_LIST("hub.feature.employeeList", Permission.VIEW_EMPLOYEES),
    EMPLOYEE_FORM("hub.feature.employeeForm", Permission.CREATE_EMPLOYEE),
    TICKETS("hub.feature.tickets", Permission.VIEW_OWN_TICKETS),
    LATEST_TICKETS("hub.feature.latestTickets", Permission.MANAGE_TICKETS),
    POOL_MONITORING("hub.feature.poolMonitoring", Permission.MONITOR_POOL),
    TIME_OFF_REQUESTS("hub.feature.timeOffRequests", Permission.VIEW_OWN_TIME_OFF),
    TIME_OFF_REVIEW("hub.feature.timeOffReview", Permission.VIEW_ALL_TIME_OFF),
    CREATE_WORK_TEAM("hub.feature.createWorkTeam", Permission.CREATE_WORK_TEAM),
    STAFF_AVAILABILITY("hub.feature.staffAvailability", Permission.VIEW_STAFF_AVAILABILITY),
    RECEIPTS("hub.feature.receipts", Permission.MANAGE_RECEIPTS),
    CREATE_COURSE("hub.feature.createCourse", Permission.CREATE_COURSE),
    CLUB_DASHBOARD("hub.feature.clubDashboard", Permission.VIEW_CLUB_DASHBOARD),
    MEMBER_COURSES("hub.feature.memberCourses", Permission.VIEW_MEMBER_COURSES),
    BOOKINGS("hub.feature.bookings", Permission.BOOK_FACILITY),
    PASSES("hub.feature.passes", Permission.VIEW_OWN_PASSES),
    FACILITY_MAP("hub.feature.facilityMap", Permission.VIEW_FACILITY_MAP),
    MY_DATA("hub.feature.myData", Permission.VIEW_OWN_DATA),
    PERSONAL_DATA_REQUESTS("hub.feature.personalDataRequests", Permission.MANAGE_PERSONAL_DATA),
    PROCESSING_RECORD("hub.feature.processingRecord", Permission.MANAGE_PERSONAL_DATA);

    
    private final String key;
    private final Permission permission;

    DevelopmentFeature(String key, Permission permission) {
        this.key = key;
        this.permission = permission;
    }

    /**
     * Returns the features whose permission is granted.
     *
     * @param granted tells whether the session holds a permission.
     * @return the features that can be launched, in the order they are declared.
     */
    public static List<DevelopmentFeature> availableTo(Predicate<Permission> granted) {
        assert granted != null : "the granted permissions cannot be null";

        return Arrays.stream(values()).filter(feature -> granted.test(feature.permission)).toList();
    }

    /** @return the name of the feature in the language in use. */
    public String text() {
        return Messages.text(key);
    }
}
