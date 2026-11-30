package ips103.app.persistence.memory;

import java.util.List;
import java.util.Map;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Pass;
import ips103.app.domain.entity.PassPurchase;
import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.entity.PoolMeasurement;
import ips103.app.domain.entity.Receipt;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.WorkPeriod;
import ips103.app.persistence.UnitOfWork;

/**
 * In-memory implementation of the {@link UnitOfWork} port, for running the
 * application without a database.
 */
public final class InMemoryUnitOfWork implements UnitOfWork {
    private final InMemorySchedules schedules = new InMemorySchedules();
    private final InMemoryPeople people = new InMemoryPeople();
    private final InMemoryEmployees employees = new InMemoryEmployees(schedules, people);
    private final InMemoryMembers members = new InMemoryMembers(people);
    private final InMemoryUsers users = new InMemoryUsers(people);
    private final InMemoryLeaveRequests leaveRequests = new InMemoryLeaveRequests(employees);
    private final InMemoryTickets tickets = new InMemoryTickets();
    private final InMemoryPoolMeasurements poolMeasurements = new InMemoryPoolMeasurements();
    private final InMemoryFacilities facilities = new InMemoryFacilities();
    private final InMemoryWorkTeams workTeams = new InMemoryWorkTeams();
    private final InMemoryPassPurchases passPurchases = new InMemoryPassPurchases();
    private final InMemoryPasses passes = new InMemoryPasses();
    private final InMemoryBookings bookings = new InMemoryBookings();

    private final InMemoryReceipts receipts = new InMemoryReceipts();
    private final InMemoryCourses courses = new InMemoryCourses();
    private final InMemoryEnrollments enrollments = new InMemoryEnrollments(courses);
    private final InMemoryPersonalDataRequests personalDataRequests = new InMemoryPersonalDataRequests();

    @Override
    public InMemoryWorkTeams forWorkTeams() {
        return workTeams;
    }

    /** {@inheritDoc} */
    @Override
    public InMemoryEmployees forEmployees() {
        return employees;
    }

    /** {@inheritDoc} */
    @Override
    public InMemorySchedules forSchedules() {
        return schedules;
    }

    /** {@inheritDoc} */
    @Override
    public InMemoryTickets forTickets() {
        return tickets;
    }

    @Override
    public InMemoryPoolMeasurements forPoolMeasurements() {
        return poolMeasurements;
    }

    /** {@inheritDoc} */
    @Override
    public InMemoryFacilities forFacilities() {
        return facilities;
    }

    /** {@inheritDoc} */
    @Override
    public InMemoryUsers forUsers() {
        return users;
    }

    /** {@inheritDoc} */
    @Override
    public InMemoryMembers forMembers() {
        return members;
    }

    /** {@inheritDoc} */
    @Override
    public InMemoryLeaveRequests forLeaveRequests() {
        return leaveRequests;
    }

    @Override
    public InMemoryPassPurchases forPassPurchases() { return passPurchases; }

    @Override
    public InMemoryPasses forPasses() {
        return passes;
    }

    @Override
    public InMemoryBookings forBookings() {
        return bookings;
    }

    /** {@inheritDoc} */
    @Override
    public InMemoryReceipts forReceipts() {
        return receipts;
    }

    /** {@inheritDoc} */
    @Override
    public InMemoryEnrollments forEnrollments() {
        return enrollments;
    }

    /** {@inheritDoc} */
    @Override
    public InMemoryCourses forCourses() {
        return courses;
    }

    /** {@inheritDoc} */
    @Override
    public InMemoryPeople forPeople() {
        return people;
    }

    /** {@inheritDoc} */
    @Override
    public InMemoryPersonalDataRequests forPersonalDataRequests() {
        return personalDataRequests;
    }

    Snapshot snapshot() {
        return new Snapshot(people.snapshot(), employees.snapshot(), members.snapshot(),
                schedules.snapshotSchedules(), schedules.snapshotPeriods(), leaveRequests.snapshot(),
                tickets.snapshot(), facilities.snapshot(), workTeams.snapshot(), passes.snapshot(), passPurchases.snapshot(),
                bookings.snapshot(), receipts.snapshot(), poolMeasurements.snapshot(), courses.snapshot(), enrollments.snapshot(),
                personalDataRequests.snapshot(), users.snapshot());
    }

    void restore(Snapshot snapshot) {
        people.restore(snapshot.people());
        employees.restore(snapshot.employees());
        members.restore(snapshot.members());
        schedules.restore(snapshot.schedules(), snapshot.periods());
        leaveRequests.restore(snapshot.leaveRequests());
        tickets.restore(snapshot.tickets());
        facilities.restore(snapshot.facilities());
        workTeams.restore(snapshot.workTeams());
        passes.restore(snapshot.passes());
        passPurchases.restore(snapshot.passPurchases());
        bookings.restore(snapshot.bookings());

        receipts.restore(snapshot.receipts());
        poolMeasurements.restore(snapshot.poolMeasurements());
        courses.restore(snapshot.courses());
        enrollments.restore(snapshot.enrollments());
        personalDataRequests.restore(snapshot.personalDataRequests());
        users.restore(snapshot.users());
    }

    /**
     * Copy of the in-memory data, to restore it when a transaction fails.
     *
     * @param people        people by id.
     * @param employees     employees by id.
     * @param members       members by id.
     * @param schedules     schedules by id.
     * @param periods       work periods by schedule id.
     * @param leaveRequests PTO requests by id.
     */
    record Snapshot(InMemoryPeople.Snapshot people, Map<Long, Employee> employees, Map<Long, Member> members,
            Map<Long, Schedule> schedules,
            Map<Long, List<WorkPeriod>> periods, Map<Long, LeaveRequest> leaveRequests,
            InMemoryTickets.Snapshot tickets, Map<Long, Facility> facilities, Map<Long, String> workTeams,
            Map<Long, Pass> passes, Map<Long, PassPurchase> passPurchases, Map<Long, Booking> bookings, Map<Long, Receipt> receipts,
            Map<Long, PoolMeasurement> poolMeasurements, InMemoryCourses.Snapshot courses,
            InMemoryEnrollments.Snapshot enrollments, Map<Long, PersonalDataRequest> personalDataRequests,
            Map<Long, User> users) {
    }

}
