package ips103.app.service.personaldata.impl.command.utils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.Course;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.entity.Ticket;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.WorkPeriod;
import ips103.app.domain.entity.WorkTeam;
import ips103.app.persistence.Tickets;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.personaldata.PersonalDataService.Account;
import ips103.app.service.personaldata.PersonalDataService.CoachedCourse;
import ips103.app.service.personaldata.PersonalDataService.Employment;
import ips103.app.service.personaldata.PersonalDataService.HeldBooking;
import ips103.app.service.personaldata.PersonalDataService.HeldChange;
import ips103.app.service.personaldata.PersonalDataService.HeldComment;
import ips103.app.service.personaldata.PersonalDataService.HeldMeasurement;
import ips103.app.service.personaldata.PersonalDataService.HeldTicket;
import ips103.app.service.personaldata.PersonalDataService.Involvement;
import ips103.app.service.personaldata.PersonalDataService.Membership;
import ips103.app.service.personaldata.PersonalDataService.PersonalData;
import ips103.app.service.personaldata.PersonalDataService.WaitingCourse;
import ips103.app.service.utils.BusinessChecks;

/**
 * Reads everything the club holds about a person, each role with what hangs from
 * it, the same whether the person sees it or downloads it.
 */
public final class PersonalDataReader {
    private PersonalDataReader() {
    }

    /**
     * Reads the data of a person.
     *
     * @param work     operations available during the command.
     * @param personId person whose data are read.
     * @return the data of the person.
     * @throws BusinessException if there is no such person.
     */
    public static PersonalData read(UnitOfWork work, long personId) throws BusinessException {
        Person person = BusinessChecks.requirePresent(work.forPeople().findById(personId),
                "There is no person " + personId);
        Optional<User> account = work.forUsers().findByPersonId(personId);
        Optional<Employee> employee = work.forEmployees().findByPersonId(personId);
        Optional<Member> member = work.forMembers().findByPersonId(personId);
        Map<Long, String> facilities = work.forFacilities().findAll().stream()
                .collect(Collectors.toMap(Facility::getId, Facility::getName));

        Optional<Long> memberId = member.map(Member::getId);
        Optional<Long> employeeId = employee.map(Employee::getId);
        return new PersonalData(person,
                account.map(user -> new Account(user.getUsername(), user.getRole())),
                employee.map(found -> employmentOf(found, work, facilities)),
                member.map(found -> membershipOf(found, work)),
                of(memberId, work.forPasses()::findAllOf),
                of(memberId, id -> work.forBookings().findOfMember(id).stream()
                        .map(booking -> heldBy(booking, id, facilities)).toList()),
                of(memberId, work.forEnrollments()::findOfMember),
                of(memberId, work.forReceipts()::findOfMember),
                of(employeeId, work.forLeaveRequests()::findByEmployee),
                of(employeeId, id -> ticketsOf(id, work, facilities)),
                work.forPersonalDataRequests().findOfPerson(personId),
                work.forPeople().isFindable(personId));
    }

    private static Employment employmentOf(Employee employee, UnitOfWork work, Map<Long, String> facilities) {
        long id = employee.getId();
        Optional<String> team = Optional.ofNullable(employee.getWorkTeamId())
                .flatMap(work.forWorkTeams()::findById).map(WorkTeam::getName);
        List<WorkPeriod> schedule = work.forSchedules().findById(employee.getScheduleId())
                .map(Schedule::getPeriods).orElse(List.of());
        Tickets tickets = work.forTickets();
        return new Employment(id, employee.isActive(), team, schedule,
                tickets.findCommentsBy(id).stream().map(comment -> new HeldComment(comment.getTicketId(),
                        comment.getKind(), comment.getText(), comment.getCreatedAt())).toList(),
                tickets.findHistoryBy(id).stream().map(entry -> new HeldChange(entry.getTicketId(),
                        entry.getField(), Optional.ofNullable(entry.getOldValue()),
                        Optional.ofNullable(entry.getNewValue()), entry.getChangedAt())).toList(),
                work.forPoolMeasurements().findOfEmployee(id).stream().map(measurement -> new HeldMeasurement(
                        facilities.getOrDefault(measurement.poolId(), ""), measurement.measuredAt())).toList(),
                work.forCourses().findOfCoach(id).stream().map(course -> new CoachedCourse(course.getName(),
                        course.getStartDate(), course.getEndDate())).toList());
    }

    private static Membership membershipOf(Member member, UnitOfWork work) {
        long id = member.getId();
        List<WaitingCourse> waiting = work.forEnrollments().findWaitingOf(id).stream()
                .map(entry -> new WaitingCourse(work.forCourses().findById(entry.getCourseId()).map(Course::getName)
                        .orElse(""), entry.getJoinedOn()))
                .toList();
        return new Membership(id, member.isActive(), member.getCategory(), member.isFamilyEligible(),
                work.forPassPurchases().findOfMember(id), waiting);
    }

    /** The tickets the employee opened or reported, and those assigned to them, each once. */
    private static List<HeldTicket> ticketsOf(long employeeId, UnitOfWork work, Map<Long, String> facilities) {
        Map<Long, Ticket> found = new LinkedHashMap<>();
        Map<Long, List<Involvement>> involvement = new LinkedHashMap<>();
        for (Ticket ticket : work.forTickets().findByAuthorOrReporter(employeeId)) {
            found.put(ticket.getId(), ticket);
            involvement.computeIfAbsent(ticket.getId(), id -> new ArrayList<>())
                    .add(ticket.getAuthorId() == employeeId ? Involvement.AUTHOR : Involvement.REPORTER);
        }
        for (Ticket ticket : work.forTickets().findByAssignee(employeeId)) {
            found.putIfAbsent(ticket.getId(), ticket);
            involvement.computeIfAbsent(ticket.getId(), id -> new ArrayList<>()).add(Involvement.ASSIGNEE);
        }
        return found.values().stream()
                .sorted(Comparator.comparing(Ticket::getOpenedOn).thenComparingLong(Ticket::getId).reversed())
                .map(ticket -> new HeldTicket(ticket.getId(), facilities.getOrDefault(ticket.getFacilityId(), ""),
                        ticket.getType(), ticket.getStatus(), ticket.getOpenedOn(), ticket.getDescription(),
                        List.copyOf(involvement.get(ticket.getId()))))
                .toList();
    }

    private static HeldBooking heldBy(Booking booking, long memberId, Map<Long, String> facilities) {
        return new HeldBooking(facilities.getOrDefault(booking.getFacilityId(), ""), booking.getKind(),
                booking.getStart(), booking.getEnd(), booking.getStatus(), booking.getBookerId() == memberId,
                booking.getAttendees().size());
    }

    /** What hangs from a role, empty when the person does not hold it. */
    private static <T> List<T> of(Optional<Long> roleId, Function<Long, List<T>> read) {
        return roleId.map(read).orElse(List.of());
    }
}
