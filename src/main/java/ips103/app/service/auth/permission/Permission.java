package ips103.app.service.auth.permission;

/**
 * Use case of the application that a role may be granted.
 */
public enum Permission {
    /** Inspect the course catalog and one's own participation. */
    VIEW_MEMBER_COURSES,
    /** Sign up, join a course queue, or quit one's own enrollment. */
    MANAGE_OWN_COURSE_ENROLLMENTS,
    /** Quote and buy multi-use passes for oneself. */
    PURCHASE_PASSES,
    /** Inspect one's own pass history and remaining uses. */
    VIEW_OWN_PASSES,
    /** Enter pool water measurements and read pool monitoring data. */
    MONITOR_POOL,
    /** Register a new employee with its weekly schedule. */
    CREATE_EMPLOYEE,
    /** Change the data and the weekly schedule of an employee. */
    EDIT_EMPLOYEE,
    /** De-register an employee. */
    DELETE_EMPLOYEE,
    /** Look up any employee, its schedule and the pages of employees. */
    VIEW_EMPLOYEES,
    /** List the active employees, to pick one or to show their names. */
    LIST_ACTIVE_EMPLOYEES,
    /** Read the employee the person of the session is. */
    VIEW_OWN_EMPLOYEE,
    /** Read the own PTO requests and the days left. */
    VIEW_OWN_TIME_OFF,
    /** Request PTO for oneself. */
    REQUEST_TIME_OFF,
    /** Cancel an own PTO request. */
    CANCEL_TIME_OFF,
    /** Read all PTO requests and decisions across all employees. */
    VIEW_ALL_TIME_OFF,
    /** Grant or deny a pending PTO request. */
    DECIDE_TIME_OFF,
    /** List the facilities. */
    LIST_FACILITIES,
    /** Report an incident in a facility. */
    OPEN_TICKET,
    /** Read the tickets one opened, reported or was assigned, with their comments and history. */
    VIEW_OWN_TICKETS,
    /** Comment on a ticket one opened or reported. */
    COMMENT_TICKET,
    /** Ask for details on or close a ticket assigned to oneself. */
    RESOLVE_TICKET,
    /** See the latest unclosed tickets of every facility and manage them. */
    MANAGE_TICKETS,
    /** Create a work team of employees and facilities. */
    CREATE_WORK_TEAM,
    /** Book a facility, alone or with a group of members. */
    BOOK_FACILITY,
    /** Read the own bookings and the uses left on the own passes. */
    VIEW_OWN_BOOKINGS,
    /** Cancel a booking one made, before it starts. */
    CANCEL_BOOKING,
    /** Change who attends a group booking one made, before it starts. */
    CHANGE_ATTENDEES,
    /** See the club map: opening hours, open or closed and how busy each facility is. */
    VIEW_FACILITY_MAP,
    /** See the unresolved tickets of every facility on the map. */
    VIEW_FACILITY_TICKETS,
    /** See which team covers each facility and how its staff is allocated. */
    VIEW_STAFF_ALLOCATION,
    /** Generate the receipts of a month and list them. */
    MANAGE_RECEIPTS,
    /** Check which employees are working, off shift or on holiday at a moment. */
    VIEW_STAFF_AVAILABILITY,
    /** Create a course with its days, time, facility, coach and capacity. */
    CREATE_COURSE,
    /** See the metrics that tell the overall state of the club over some days. */
    VIEW_CLUB_DASHBOARD,
    /** See everything the club holds about oneself. */
    VIEW_OWN_DATA,
    /** Ask the administrator to erase one's personal data. */
    REQUEST_ERASURE,
    /** Correct one's personal data, and ask the administrator for a new NIF. */
    RECTIFY_OWN_DATA,
    /** Download everything the club holds about oneself. */
    EXPORT_OWN_DATA,
    /** Object to other members finding oneself and adding one to their bookings. */
    OBJECT_OWN_DATA,
    /** Handle the requests over personal data: carry them out or turn them down. */
    MANAGE_PERSONAL_DATA
}
