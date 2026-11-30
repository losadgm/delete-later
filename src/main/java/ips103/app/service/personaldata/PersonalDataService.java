package ips103.app.service.personaldata;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.entity.Pass;
import ips103.app.domain.entity.PassPurchase;
import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.entity.Receipt;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.entity.WorkPeriod;
import ips103.app.domain.value.BookingKind;
import ips103.app.domain.value.BookingStatus;
import ips103.app.domain.value.MemberCategory;
import ips103.app.domain.value.MemberCourse;
import ips103.app.domain.value.PersonalDataRight;
import ips103.app.domain.value.TicketCommentType;
import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.value.TicketType;
import ips103.app.service.exceptions.BusinessException;

/**
 * Use cases of the rights a person has over the data the club holds about them.
 */
public interface PersonalDataService {

    /**
     * Returns everything the club holds about a person, and records that they
     * asked for it.
     *
     * @param personId person whose data are read; only that person may read them.
     * @return the data of the person.
     * @throws BusinessException if there is no such person, or the session may not
     *                           read their data.
     */
    PersonalData myData(long personId) throws BusinessException;

    /**
     * Asks the administrator to erase the personal data of a person. The request
     * cannot be withdrawn; the person keeps using the club until it is carried out.
     *
     * @param personId     person whose data are to be erased; only that person may.
     * @param confirmation what the person typed to confirm: their username.
     * @return the request, pending.
     * @throws BusinessException if there is no such person, their data are already
     *                           erased or asked to be, the confirmation does not
     *                           match, or the session may not ask for it.
     */
    PersonalDataRequest requestErasure(long personId, String confirmation) throws BusinessException;

    /**
     * Packs everything the club holds about a person, one CSV per block in a ZIP,
     * so they can take it elsewhere; the download is recorded.
     *
     * @param personId person whose data are downloaded; only that person may.
     * @return the ZIP.
     * @throws BusinessException if there is no such person or the session may not
     *                           download them.
     */
    byte[] export(long personId) throws BusinessException;

    /**
     * Lets a person object to other members finding them and adding them to their
     * bookings, or withdraw the objection; the bookings already made keep them.
     *
     * @param personId person who decides; only that person may.
     * @param findable whether other members may find them.
     * @throws BusinessException if there is no such person or the session may not
     *                           decide for them.
     */
    void setFindable(long personId, boolean findable) throws BusinessException;

    /**
     * Corrects the name, surname, email and address of a person, and asks the
     * administrator for a new NIF when it differs from the one they have.
     *
     * @param personId   person whose data are corrected; only that person may.
     * @param correction the data as the person wants them.
     * @return the person as saved.
     * @throws BusinessException if there is no such person, a rule is broken, or
     *                           the session may not correct them.
     */
    Person correct(long personId, Correction correction) throws BusinessException;

    /**
     * The personal data as the person wants them.
     *
     * @param version      version of the person that was read, so a change made
     *                     meanwhile is not overwritten.
     * @param nif          NIF; another one is a request to the administrator.
     * @param name         name.
     * @param surname      surname.
     * @param email        email.
     * @param addressLine1 first line of the address.
     * @param addressLine2 second line of the address, empty when there is none.
     */
    record Correction(int version, String nif, String name, String surname, String email, String addressLine1,
            String addressLine2) {

        /**
         * Creates the correction.
         *
         * @param version      version of the person that was read.
         * @param nif          NIF; empty when none.
         * @param name         name; empty when none.
         * @param surname      surname; empty when none.
         * @param email        email; empty when none.
         * @param addressLine1 first line of the address; empty when none.
         * @param addressLine2 second line of the address; empty when none.
         */
        public Correction {
            assert nif != null && name != null && surname != null && email != null && addressLine1 != null
                    && addressLine2 != null : "the data cannot be null, but empty";
        }

        /** @return the same data without the spaces around them, the NIF in capitals. */
        public Correction trimmed() {
            return new Correction(version, nif.trim().toUpperCase(), name.trim(), surname.trim(), email.trim(),
                    addressLine1.trim(), addressLine2.trim());
        }

        /**
         * @param person the person as stored.
         * @return whether the person already holds these data, the NIF aside.
         */
        public boolean sameAs(Person person) {
            return name.equals(person.getName()) && surname.equals(person.getSurname())
                    && email.equals(person.getEmail()) && addressLine1.equals(person.getAddressLine1())
                    && addressLine2.equals(person.getAddressLine2());
        }
    }

    /**
     * Everything the club holds about a person. Other people appear only by count.
     *
     * @param person      personal data.
     * @param account     the account the person signs in with, if any.
     * @param employment  the employment of the person, if they are or were an
     *                    employee.
     * @param membership  the membership of the person, if they are or were a member.
     * @param passes      passes bought, the latest first.
     * @param bookings    bookings attended, the latest first.
     * @param courses     courses enrolled in, the latest first.
     * @param receipts    receipts issued, the latest first.
     * @param timeOff     time off requested.
     * @param tickets     tickets opened, reported or handled, the latest first.
     * @param requests    rights exercised over these data, the latest first.
     * @param findable    whether other members may find the person and add them to
     *                    their bookings.
     */
    record PersonalData(Person person, Optional<Account> account, Optional<Employment> employment,
            Optional<Membership> membership, List<Pass> passes, List<HeldBooking> bookings,
            List<MemberCourse> courses, List<Receipt> receipts, List<LeaveRequest> timeOff,
            List<HeldTicket> tickets, List<PersonalDataRequest> requests, boolean findable) {

        /**
         * @return the erasure the person asked for and the administrator has not
         *         carried out yet, if any.
         */
        public Optional<PersonalDataRequest> pendingErasure() {
            return pending(PersonalDataRight.ERASE);
        }

        /**
         * @return the change of NIF the person asked for and the administrator has
         *         not resolved yet, if any.
         */
        public Optional<PersonalDataRequest> pendingNifChange() {
            return pending(PersonalDataRight.CHANGE_NIF);
        }

        private Optional<PersonalDataRequest> pending(PersonalDataRight kind) {
            return requests.stream().filter(request -> request.isPending() && request.getKind() == kind).findFirst();
        }
    }

    /**
     * Account a person signs in with.
     *
     * @param username what the person signs in with.
     * @param role     what the account may do.
     */
    record Account(String username, Role role) {
    }

    /**
     * Employment of a person, with what they did at the club that names them.
     *
     * @param number       employee number.
     * @param active       whether they still work at the club.
     * @param workTeam     name of their work team, if they have one.
     * @param schedule     their weekly schedule, day by day.
     * @param comments     comments they wrote on tickets, the latest first.
     * @param changes      changes they made to tickets, the latest first.
     * @param measurements measurements of the pool water they took, the latest first.
     * @param coached      courses they give or gave, the latest first.
     */
    record Employment(long number, boolean active, Optional<String> workTeam, List<WorkPeriod> schedule,
            List<HeldComment> comments, List<HeldChange> changes, List<HeldMeasurement> measurements,
            List<CoachedCourse> coached) {
    }

    /**
     * Membership of a person.
     *
     * @param number         member number.
     * @param active         whether the membership is in force.
     * @param category       the category of the member, which may depend on their age.
     * @param familyEligible whether the member may have the family discount.
     * @param purchases      purchases of passes, with how they were paid, the latest first.
     * @param waiting        courses the member waits for a place in.
     */
    record Membership(long number, boolean active, MemberCategory category, boolean familyEligible,
            List<PassPurchase> purchases, List<WaitingCourse> waiting) {
    }

    /**
     * A course a member waits for a place in.
     *
     * @param course name of the course.
     * @param since  day the member joined the waiting list.
     */
    record WaitingCourse(String course, LocalDate since) {
    }

    /**
     * A comment a person wrote on a ticket.
     *
     * @param ticketId number of the ticket.
     * @param kind     what the comment is.
     * @param text     what they wrote.
     * @param at       when.
     */
    record HeldComment(long ticketId, TicketCommentType kind, String text, LocalDateTime at) {
    }

    /**
     * A change a person made to a ticket.
     *
     * @param ticketId number of the ticket.
     * @param field    what changed.
     * @param from     the value before, empty when there was none.
     * @param to       the value after, empty when there is none.
     * @param at       when.
     */
    record HeldChange(long ticketId, String field, Optional<String> from, Optional<String> to, LocalDateTime at) {
    }

    /**
     * A measurement of the pool water a person took.
     *
     * @param pool stored name of the pool.
     * @param at   when.
     */
    record HeldMeasurement(String pool, LocalDateTime at) {
    }

    /**
     * A course a person gives or gave.
     *
     * @param course    name of the course.
     * @param startDate first day.
     * @param endDate   last day.
     */
    record CoachedCourse(String course, LocalDate startDate, LocalDate endDate) {
    }

    /** How a person is involved in a ticket. */
    enum Involvement {
        /** They opened it. */
        AUTHOR,
        /** They reported the same problem, merged into it. */
        REPORTER,
        /** It is assigned to them. */
        ASSIGNEE
    }

    /**
     * Booking a person attends.
     *
     * @param facility  stored name of the facility.
     * @param kind      individual or group.
     * @param start     start of its first slot.
     * @param end       end of its last slot.
     * @param status    active or cancelled.
     * @param booker    whether the person made it.
     * @param attendees how many people attend, the person included.
     */
    record HeldBooking(String facility, BookingKind kind, LocalDateTime start, LocalDateTime end,
            BookingStatus status, boolean booker, int attendees) {
    }

    /**
     * Ticket a person opened, reported or handles.
     *
     * @param id          number of the ticket.
     * @param facility    stored name of the facility.
     * @param type        what is wrong.
     * @param status      where it stands.
     * @param openedOn    day it was opened.
     * @param description what the author wrote.
     * @param involvement how the person is involved, in the order of the enum.
     */
    record HeldTicket(long id, String facility, TicketType type, TicketStatus status, LocalDate openedOn,
            String description, List<Involvement> involvement) {
    }
}
