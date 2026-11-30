package ips103.app.presentation.swing.facilitymap;

/**
 * What the details of a facility lead to in the rest of the application, each one
 * offered only to a session that may do it.
 */
public enum FacilityAction {
    /** Book the facility, as a member. */
    BOOK,
    /** Open a ticket about the facility, as an employee. */
    NEW_TICKET,
    /** See the tickets of the facility one takes part in, as an employee. */
    SEE_TICKETS,
    /** Create a team for a facility that has none, as the administrator. */
    CREATE_TEAM
}
