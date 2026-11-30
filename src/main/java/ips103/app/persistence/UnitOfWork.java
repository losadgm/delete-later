package ips103.app.persistence;

/**
 * Data access unit.
 */
public interface UnitOfWork {
    /** Access to append-only pool measurements in this transaction. */
    PoolMeasurements forPoolMeasurements();


    /** @return the work teams of the unit of work. */
    WorkTeams forWorkTeams();

    /**
     * Returns the access to the employees.
     *
     * @return the employees of the unit of work.
     */
    Employees forEmployees();

    /**
     * Returns the access to the schedules and their work periods.
     *
     * @return the schedules of the unit of work.
     */
    Schedules forSchedules();

    /**
     * Returns the access to the users, the accounts of the application.
     *
     * @return the users of the unit of work.
     */
    Users forUsers();

    /**
     * Returns the access to the members of the facilities.
     *
     * @return the members of the unit of work.
     */
    Members forMembers();

    /**
     * Returns the access to PTO requests.
     *
     * @return the leave requests of the unit of work.
     */
    LeaveRequests forLeaveRequests();

    /**
     * Returns the access to the tickets.
     *
     * @return the tickets of the unit of work.
     */
    Tickets forTickets();

    /**
     * Returns the access to the facilities.
     *
     * @return the facilities of the unit of work.
     */
    Facilities forFacilities();

    /**
     * Returns the repository of the multi-use passes.
     *
     * @return the passes of this unit of work.
     */
    Passes forPasses();

    /** Purchase headers in this transaction. */
    PassPurchases forPassPurchases();

    /**
     * Returns the repository of the bookings.
     *
     * @return the bookings of this unit of work.
     */
    Bookings forBookings();

    /**
     * Returns the access to the receipts of the members.
     *
     * @return the receipts of the unit of work.
     */
    Receipts forReceipts();

    /**
     * Returns the access to the enrollments of the members in the courses.
     *
     * @return the enrollments of the unit of work.
     */
    Enrollments forEnrollments();

    /**
     * Returns the access to the courses of the club.
     *
     * @return the courses of the unit of work.
     */
    Courses forCourses();

    /**
     * Returns the access to the personal data of the people.
     *
     * @return the people of the unit of work.
     */
    People forPeople();

    /**
     * Returns the access to the log of the rights exercised over personal data.
     *
     * @return the requests of the unit of work.
     */
    PersonalDataRequests forPersonalDataRequests();
}
