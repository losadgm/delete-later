package ips103.app.service.personaldata.impl.command.utils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.BookingAttendee;
import ips103.app.domain.entity.CourseEnrollment;
import ips103.app.domain.entity.CourseWaitingEntry;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.entity.User;
import ips103.app.domain.value.BookingStatus;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.domain.value.PersonalDataRequestStatus;
import ips103.app.domain.value.PersonalDataRight;
import ips103.app.domain.validation.personaldata.ErasureFacts;
import ips103.app.domain.validation.personaldata.ErasureRequestFacts;
import ips103.app.persistence.Enrollments;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.booking.impl.command.utils.Attendance;
import ips103.app.service.course.impl.command.QuitCourse;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * What erasing a person does, whoever asks for it: the person leaves what is still
 * to come, their account goes and their personal data are anonymised in place, so
 * the history of others and the receipts the law keeps stay whole.
 *
 * @param person   the person to erase.
 * @param account  their account, if any.
 * @param employee their employment, if any.
 * @param member   their membership, if any.
 */
public record Erasure(Person person, Optional<User> account, Optional<Employee> employee, Optional<Member> member) {

    /**
     * Reads what an erasure works with.
     *
     * @param work     operations available during the command.
     * @param personId person to erase.
     * @return the person and their roles.
     * @throws BusinessException if there is no such person.
     */
    public static Erasure of(UnitOfWork work, long personId) throws BusinessException {
        Person person = BusinessChecks.requirePresent(work.forPeople().findById(personId),
                "There is no person " + personId);
        return new Erasure(person, work.forUsers().findByPersonId(personId),
                work.forEmployees().findByPersonId(personId), work.forMembers().findByPersonId(personId));
    }

    /**
     * The facts the rules of asking for an erasure look at: the person confirms with
     * their username or, without an account, with their NIF.
     *
     * @param work  operations available during the command.
     * @param typed what was typed to confirm.
     * @return the facts.
     */
    public ErasureRequestFacts requestFacts(UnitOfWork work, String typed) {
        return new ErasureRequestFacts(person.isErased(),
                PendingRequests.of(work, person.getId(), PersonalDataRight.ERASE).isPresent(), confirmation(), typed);
    }

    /**
     * @return what confirms an erasure of this person: their username or, without an
     *         account, their NIF.
     */
    public String confirmation() {
        return account.map(User::getUsername).orElse(person.getNif());
    }

    /**
     * The facts the rules of carrying out an erasure look at.
     *
     * @param request the request to carry out.
     * @return the facts.
     */
    public ErasureFacts factsFor(PersonalDataRequest request) {
        return new ErasureFacts(request.isPending(), employee.map(Employee::isActive).orElse(false));
    }

    /**
     * Erases the person and marks the request carried out. Whatever else the person
     * asked for is turned down: once erased there is nobody to give it to, and what
     * it asked for, such as a new NIF, is not kept.
     *
     * @param work       operations available during the command.
     * @param request    the request of erasure, pending.
     * @param resolvedBy person who carries it out.
     * @param now        when.
     * @throws BusinessException if a course of the member cannot be left.
     */
    public void apply(UnitOfWork work, PersonalDataRequest request, long resolvedBy, LocalDateTime now)
            throws BusinessException {
        if (member.isPresent()) {
            leaveTheCourses(work, member.orElseThrow(), now);
            leaveTheClub(work, member.orElseThrow(), now);
        }
        employee.ifPresent(found -> dropPendingTimeOff(work, found));
        account.ifPresent(work.forUsers()::delete);
        work.forPeople().anonymise(person);
        for (PersonalDataRequest other : work.forPersonalDataRequests().findOfPerson(person.getId()))
            if (other.isPending() && other.getId() != request.getId()) {
                other.resolve(PersonalDataRequestStatus.REJECTED, resolvedBy, now);
                work.forPersonalDataRequests().update(other);
            }
        request.resolve(PersonalDataRequestStatus.DONE, resolvedBy, now);
        work.forPersonalDataRequests().update(request);
    }

    /**
     * Leaves the waiting lists, and the courses as quitting one does, so the first
     * one waiting takes the place. The months already enrolled are still charged.
     */
    private static void leaveTheCourses(UnitOfWork work, Member member, LocalDateTime now) throws BusinessException {
        Enrollments enrollments = work.forEnrollments();
        // An entry already removed by someone else is gone all the same.
        for (CourseWaitingEntry entry : enrollments.findWaitingOf(member.getId()))
            enrollments.removeWaiting(entry.getId());
        // Quitting reads the day from a clock: the one of the erasure.
        ZoneId zone = ZoneId.systemDefault();
        Clock today = Clock.fixed(now.atZone(zone).toInstant(), zone);
        for (CourseEnrollment episode : enrollments.findActiveOf(member.getId()))
            new QuitCourse(member.getId(), episode.getCourseId(), today).execute(work);
    }

    /**
     * Ends the membership and leaves the bookings still to come: the ones the member
     * made are cancelled, everyone getting their use back; the member leaves the
     * others, unless a group would be left below its minimum.
     */
    private static void leaveTheClub(UnitOfWork work, Member member, LocalDateTime now) {
        long memberId = member.getId();
        for (Booking booking : work.forBookings().findOfMember(memberId)) {
            if (!booking.isActive() || booking.hasStarted(now))
                continue;
            if (booking.getBookerId() == memberId) {
                booking.getAttendees().forEach(attendee -> Attendance.giveBack(work, attendee));
                booking.setStatus(BookingStatus.CANCELLED);
            } else {
                List<BookingAttendee> staying = new ArrayList<>(booking.getAttendees());
                if (!staying.removeIf(attendee -> attendee.getMemberId() == memberId)
                        || !booking.validateAttendees(staying.stream().map(BookingAttendee::getMemberId).toList())
                                .isValid())
                    continue;
                booking.getAttendees().stream().filter(attendee -> attendee.getMemberId() == memberId)
                        .forEach(attendee -> Attendance.giveBack(work, attendee));
                booking.setAttendees(staying);
            }
            booking.setUpdatedAt(now);
            work.forBookings().update(booking);
        }
        if (member.isActive())
            work.forMembers().deactivate(member);
    }

    /** The time off still waiting for a decision is withdrawn: no one will take it. */
    private static void dropPendingTimeOff(UnitOfWork work, Employee employee) {
        for (LeaveRequest request : work.forLeaveRequests().findByEmployee(employee.getId()))
            if (request.getStatus() == LeaveRequestStatus.PENDING)
                work.forLeaveRequests().deletePending(employee.getId(), request.getId(), request.getVersion());
    }
}
