package ips103.app.domain.value;

import java.util.List;

import ips103.app.domain.entity.User.Role;

/**
 * Activity of the club that processes personal data, as its record of processing
 * activities lists it (art. 30 GDPR): on what grounds, and which roles reach the
 * data besides the person themselves.
 */
public enum ProcessingActivity {
    /** The members and their membership. Other members see only a username and a short name. */
    MEMBERS(List.of(LegalBasis.CONTRACT), List.of(Role.MEMBER, Role.ADMIN)),
    /** The employees, their employment and their schedules. */
    EMPLOYEES(List.of(LegalBasis.CONTRACT, LegalBasis.LEGAL_OBLIGATION), List.of(Role.OPERATOR, Role.ADMIN)),
    /** The accounts that sign in to the application, with their role. */
    ACCOUNTS(List.of(LegalBasis.CONTRACT), List.of(Role.ADMIN)),
    /** The bookings of the facilities, with their attendees. */
    BOOKINGS(List.of(LegalBasis.CONTRACT), List.of(Role.MEMBER, Role.ADMIN)),
    /** The passes bought and the receipts issued for them. */
    PASSES_AND_RECEIPTS(List.of(LegalBasis.CONTRACT, LegalBasis.LEGAL_OBLIGATION), List.of(Role.ADMIN)),
    /** The courses and who is enrolled or waiting in them. */
    COURSES(List.of(LegalBasis.CONTRACT), List.of(Role.ADMIN)),
    /** The time off the employees ask for. */
    TIME_OFF(List.of(LegalBasis.CONTRACT, LegalBasis.LEGAL_OBLIGATION), List.of(Role.ADMIN)),
    /** The tickets of the facilities, with who opened and who handles them. */
    TICKETS(List.of(LegalBasis.LEGITIMATE_INTEREST), List.of(Role.OPERATOR, Role.ADMIN)),
    /** The requests people make over their data, kept to show how each was handled. */
    REQUESTS(List.of(LegalBasis.LEGAL_OBLIGATION), List.of(Role.ADMIN));

    private final List<LegalBasis> bases;
    private final List<Role> access;

    ProcessingActivity(List<LegalBasis> bases, List<Role> access) {
        this.bases = bases;
        this.access = access;
    }

    /**
     * @return the grounds of the activity, the main one first.
     */
    public List<LegalBasis> bases() {
        return bases;
    }

    /**
     * @return the roles that reach its data besides the person themselves, the
     *         lowest first.
     */
    public List<Role> access() {
        return access;
    }
}
