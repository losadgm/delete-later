package ips103.app;

import ips103.app.persistence.sql.impl.SqlCommandExecutor;
import ips103.app.persistence.sql.impl.utils.Database;
import ips103.app.service.CommandExecutor;
import ips103.app.service.pass.PassService;
import ips103.app.service.pass.impl.PassServiceImpl;
import ips103.app.service.MutableClock;
import ips103.app.service.auth.guard.Authorization;
import ips103.app.service.auth.guard.GuardedExecutor;
import ips103.app.service.auth.session.Session;
import ips103.app.service.booking.BookingService;
import ips103.app.service.booking.change.BookingChangeService;
import ips103.app.service.booking.change.impl.BookingChangeServiceImpl;
import ips103.app.service.booking.impl.BookingServiceImpl;
import ips103.app.service.course.CourseService;
import ips103.app.service.course.CourseEnrollmentService;
import ips103.app.service.course.impl.CourseEnrollmentServiceImpl;
import ips103.app.service.course.impl.CourseServiceImpl;
import ips103.app.service.employee.EmployeeService;
import ips103.app.service.employee.impl.EmployeeServiceImpl;
import ips103.app.service.dashboard.ClubDashboardService;
import ips103.app.service.dashboard.impl.ClubDashboardServiceImpl;
import ips103.app.service.facilitymap.FacilityMapService;
import ips103.app.service.facilitymap.impl.FacilityMapServiceImpl;
import ips103.app.service.personaldata.PersonalDataRequestService;
import ips103.app.service.personaldata.PersonalDataService;
import ips103.app.service.personaldata.impl.PersonalDataRequestServiceImpl;
import ips103.app.service.personaldata.impl.PersonalDataServiceImpl;
import ips103.app.service.pool.PoolMonitoringService;
import ips103.app.service.pool.impl.PoolMonitoringServiceImpl;
import ips103.app.service.availability.AvailabilityService;
import ips103.app.service.availability.impl.AvailabilityServiceImpl;
import ips103.app.service.receipt.ReceiptService;
import ips103.app.service.receipt.impl.EnrollmentChargeSource;
import ips103.app.service.receipt.impl.ReceiptServiceImpl;
import ips103.app.service.timeoff.TimeOffRequestService;
import ips103.app.service.timeoff.TimeOffReviewService;
import ips103.app.service.timeoff.impl.TimeOffRequestServiceImpl;
import ips103.app.service.timeoff.impl.TimeOffReviewServiceImpl;
import ips103.app.service.user.UserService;
import ips103.app.service.user.impl.UserServiceImpl;
import ips103.app.service.ticket.TicketService;
import ips103.app.service.ticket.impl.TicketServiceImpl;
import ips103.app.service.workteam.WorkTeamService;
import ips103.app.service.workteam.impl.WorkTeamServiceImpl;

/**
 * Wires the service layer to the persistence layer and exposes its use cases.
 *
 * <p>
 * The operations over the database can also fail with
 * {@link ips103.app.service.exceptions.UnexpectedException} if the schema or the scripts fail.
 */
public final class CompositionRoot {
    private final Database database = new Database();
    private final CommandExecutor commands;

    /**
     * Single source of truth for the local date and time (mutable for development).
     */
    public final MutableClock clock = new MutableClock();

    /** Session of the application: it starts without a user. */
    public final Session session = new Session();

    /** What the user of the session may do. */
    public final Authorization authorization = new Authorization(session);

    /** Employee use cases. */
    public final EmployeeService employees;

    /** User use cases. */
    public final UserService users;

    /** PTO request use cases. */
    public final TimeOffRequestService timeOffRequests;

    /** Administrator PTO review use cases. */
    public final TimeOffReviewService timeOffReviews;

    /** Ticket use cases. */
    public final TicketService tickets;

    /** Employee pool monitoring use cases. */
    public final PoolMonitoringService poolMonitoring;

    /** Booking use cases of the members. */
    public final BookingService bookings;

    /** Purchase quotes, simulated payments and own-pass history. */
    public final PassService passes;

    /** Changes to a booking: cancelling it and changing its attendees. */
    public final BookingChangeService bookingChanges;

    /** Administrator work team use cases. */
    public final WorkTeamService workTeams;
    
    /** Administrator staff availability use cases. */
    public final AvailabilityService availability;

    /** Administrator receipt use cases. */
    public final ReceiptService receipts;

    /** Administrator course use cases. */
    public final CourseService courses;

    /** Member course catalog, enrollments and waiting lists. */
    public final CourseEnrollmentService courseEnrollments;

    /** Use cases of the club map. */
    public final FacilityMapService facilityMap;

    /** Use cases of the club dashboard. */
    public final ClubDashboardService dashboard;

    /** Rights of each person over the data the club holds about them. */
    public final PersonalDataService personalData;

    /** Requests over personal data the administrator handles. */
    public final PersonalDataRequestService personalDataRequests;

    /**
     * Creates the composition over the database.
     */
    public CompositionRoot() {
        // Upgrade existing installations without resetting their facilities or history.
        database.loadScript("/migrations/001-pool-measurements.sql");
        // Verify a backup before upgrading legacy ticket storage; already-upgraded databases are skipped.
        database.upgradePoolWaterTickets();
        database.upgradePassPurchases();
        database.upgradePassFacilities();
        database.upgradeCourseEnrollments();
        // Receipts issued before the payer was kept take the payer their member has now.
        database.upgradeReceiptPayer();
        database.loadScript("/migrations/007-personal-data-requests.sql");
        // Everyone stays findable by the other members until they object.
        database.upgradePeopleFindable();
        this.commands = new SqlCommandExecutor(database);
        CommandExecutor guarded = new GuardedExecutor(commands, authorization);
        this.employees = new EmployeeServiceImpl(guarded, session);
        this.users = new UserServiceImpl(guarded);
        this.timeOffRequests = new TimeOffRequestServiceImpl(guarded);
        this.timeOffReviews = new TimeOffReviewServiceImpl(guarded);
        this.tickets = new TicketServiceImpl(guarded, clock);
        this.poolMonitoring = new PoolMonitoringServiceImpl(guarded, session, clock);
        this.bookings = new BookingServiceImpl(guarded, clock, session);
        this.passes = new PassServiceImpl(guarded, clock);
        this.bookingChanges = new BookingChangeServiceImpl(guarded, clock);
        this.workTeams = new WorkTeamServiceImpl(guarded);
        this.facilityMap = new FacilityMapServiceImpl(guarded, clock);
        this.dashboard = new ClubDashboardServiceImpl(guarded, clock);
        this.receipts = new ReceiptServiceImpl(guarded, clock, new EnrollmentChargeSource(),
                AppProperties.get("privacy.controller").trim());
        this.courses = new CourseServiceImpl(guarded, clock, AppProperties.getInt("course.margin.hours"));
        this.courseEnrollments = new CourseEnrollmentServiceImpl(guarded, clock);
        this.availability = new AvailabilityServiceImpl(guarded);
        this.personalData = new PersonalDataServiceImpl(guarded, clock);
        this.personalDataRequests = new PersonalDataRequestServiceImpl(guarded, session, clock);
    }

    /**
     * Creates the composition over the given executor, which the tests use to run
     * the use cases against the in-memory adapter, without a database.
     *
     * @param commands executor that runs the commands of the use cases.
     */
    public CompositionRoot(CommandExecutor commands) {
        assert commands != null : "the executor cannot be null";

        this.commands = commands;
        CommandExecutor guarded = new GuardedExecutor(commands, authorization);
        this.employees = new EmployeeServiceImpl(guarded, session);
        this.users = new UserServiceImpl(guarded);
        this.timeOffRequests = new TimeOffRequestServiceImpl(guarded);
        this.timeOffReviews = new TimeOffReviewServiceImpl(guarded);
        this.tickets = new TicketServiceImpl(guarded, clock);
        this.poolMonitoring = new PoolMonitoringServiceImpl(guarded, session, clock);
        this.bookings = new BookingServiceImpl(guarded, clock, session);
        this.passes = new PassServiceImpl(guarded, clock);
        this.bookingChanges = new BookingChangeServiceImpl(guarded, clock);
        this.workTeams = new WorkTeamServiceImpl(guarded);
        this.facilityMap = new FacilityMapServiceImpl(guarded, clock);
        this.dashboard = new ClubDashboardServiceImpl(guarded, clock);
        this.receipts = new ReceiptServiceImpl(guarded, clock, new EnrollmentChargeSource(),
                AppProperties.get("privacy.controller").trim());
        this.courses = new CourseServiceImpl(guarded, clock, AppProperties.getInt("course.margin.hours"));
        this.courseEnrollments = new CourseEnrollmentServiceImpl(guarded, clock);
        this.availability = new AvailabilityServiceImpl(guarded);
        this.personalData = new PersonalDataServiceImpl(guarded, clock);
        this.personalDataRequests = new PersonalDataRequestServiceImpl(guarded, session, clock);
    }

    /**
     * Creates the schema of the database from scratch. Only the composition over
     * the database does anything.
     */
    public void createDatabase() {
        database.createDatabase();
    }

    /**
     * Loads the initial data over the schema: what the application needs to
     * work.
     */
    public void loadData() {
        database.loadData();
    }

    /**
     * Loads the demo data over the initial one, with every facility covered by a
     * team.
     */
    public void loadDemo() {
        loadDemo(DemoScenario.STAFFED);
    }

    /**
     * Loads the demo data over the initial one, in a scenario.
     *
     * @param scenario how far the work teams cover the club.
     */
    public void loadDemo(DemoScenario scenario) {
        assert scenario != null : "the scenario cannot be null";
        scenario.scripts().forEach(database::loadScript);
    }
}
