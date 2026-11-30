package ips103.app.persistence.sql.impl;

import java.sql.Connection;

import ips103.app.persistence.Bookings;
import ips103.app.persistence.Courses;
import ips103.app.persistence.Employees;
import ips103.app.persistence.Enrollments;
import ips103.app.persistence.Facilities;
import ips103.app.persistence.LeaveRequests;
import ips103.app.persistence.Members;
import ips103.app.persistence.Passes;
import ips103.app.persistence.PassPurchases;
import ips103.app.persistence.People;
import ips103.app.persistence.PersonalDataRequests;
import ips103.app.persistence.PoolMeasurements;
import ips103.app.persistence.Receipts;
import ips103.app.persistence.Schedules;
import ips103.app.persistence.Tickets;
import ips103.app.persistence.UnitOfWork;
import ips103.app.persistence.Users;
import ips103.app.persistence.WorkTeams;

/**
 * Implementation of the {@link UnitOfWork} contract over the database.
 */
public final class SqlUnitOfWork implements UnitOfWork {
    private final Employees employees;
    private final PoolMeasurements poolMeasurements;
    private final Schedules schedules;
    private final Users users;
    private final Members members;
    private final LeaveRequests leaveRequests;
    private final Tickets tickets;
    private final Facilities facilities;
    private final WorkTeams workTeams;
    private final Passes passes;
    private final PassPurchases passPurchases;
    private final Bookings bookings;
    private final Receipts receipts;
    private final Enrollments enrollments;
    private final Courses courses;
    private final People people;
    private final PersonalDataRequests personalDataRequests;

    /**
     * Creates the unit of work bound to an open connection.
     *
     * @param connection open connection of the transaction in progress.
     */
    public SqlUnitOfWork(Connection connection) {
        assert connection != null : "connection cannot be null";
        this.employees = new SqlEmployees(connection);
        this.poolMeasurements = new SqlPoolMeasurements(connection);
        this.schedules = new SqlSchedules(connection);
        this.users = new SqlUsers(connection);
        this.members = new SqlMembers(connection);
        this.leaveRequests = new SqlLeaveRequests(connection);
        this.tickets = new SqlTickets(connection);
        this.facilities = new SqlFacilities(connection);
        this.workTeams = new SqlWorkTeams(connection);
        this.passes = new SqlPasses(connection);
        this.passPurchases = new SqlPassPurchases(connection);
        this.bookings = new SqlBookings(connection);
        this.receipts = new SqlReceipts(connection);
        this.enrollments = new SqlEnrollments(connection);
        this.courses = new SqlCourses(connection);
        this.people = new SqlPeople(connection);
        this.personalDataRequests = new SqlPersonalDataRequests(connection);
    }

    /** {@inheritDoc} */
    @Override
    public Employees forEmployees() {
        return employees;
    }

    @Override
    public PoolMeasurements forPoolMeasurements() {
        return poolMeasurements;
    }

    /** {@inheritDoc} */
    @Override
    public Schedules forSchedules() {
        return schedules;
    }

    /** {@inheritDoc} */
    @Override
    public Users forUsers() {
        return users;
    }

    /** {@inheritDoc} */
    @Override
    public Members forMembers() {
        return members;
    }

    @Override
    public LeaveRequests forLeaveRequests() {
        return leaveRequests;
    }

    /** {@inheritDoc} */
    @Override
    public Tickets forTickets() {
        return tickets;
    }

    /** {@inheritDoc} */
    @Override
    public Facilities forFacilities() {
        return facilities;
    }

    @Override
    public WorkTeams forWorkTeams() {
        return workTeams;
    }

    /** {@inheritDoc} */
    @Override
    public PassPurchases forPassPurchases() {
        return passPurchases;
    }

    /** {@inheritDoc} */
    @Override
    public Passes forPasses() {
        return passes;
    }

    /** {@inheritDoc} */
    @Override
    public Bookings forBookings() {
        return bookings;
    }

    /** {@inheritDoc} */
    @Override
    public Receipts forReceipts() {
        return receipts;
    }

    /** {@inheritDoc} */
    @Override
    public Enrollments forEnrollments() {
        return enrollments;
    }
    /** {@inheritDoc} */
    @Override
    public Courses forCourses() {
        return courses;
    }

    @Override
    public People forPeople() {
        return people;
    }

    @Override
    public PersonalDataRequests forPersonalDataRequests() {
        return personalDataRequests;
    }
}
