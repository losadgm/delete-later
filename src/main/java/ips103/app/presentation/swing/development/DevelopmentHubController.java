package ips103.app.presentation.swing.development;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

import ips103.app.CompositionRoot;
import ips103.app.presentation.swing.availability.StaffAvailabilityController;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.course.CreateCourseController;
import ips103.app.presentation.swing.course.MemberCoursesController;
import ips103.app.presentation.swing.dashboard.ClubDashboardController;
import ips103.app.presentation.swing.pool.PoolListController;
import ips103.app.presentation.swing.pass.PassesController;
import ips103.app.presentation.swing.personaldata.MyDataController;
import ips103.app.presentation.swing.personaldata.PersonalDataRequestsController;
import ips103.app.presentation.swing.personaldata.ProcessingRecordController;
import ips103.app.presentation.swing.employee.form.EmployeeFormController;
import ips103.app.presentation.swing.employee.form.EmployeeFormView;
import ips103.app.presentation.swing.employee.form.EmployeeFormViewModel;
import ips103.app.presentation.swing.booking.BookingController;
import ips103.app.presentation.swing.employee.list.EmployeeListController;
import ips103.app.presentation.swing.facilitymap.FacilityMapController;
import ips103.app.presentation.swing.receipt.ReceiptsController;
import ips103.app.service.exceptions.UnexpectedException;
import ips103.app.presentation.swing.ticket.admin.LatestTicketsController;
import ips103.app.presentation.swing.ticket.list.TicketsController;
import ips103.app.presentation.swing.requests.TimeOffRequestView;
import ips103.app.presentation.swing.requests.review.TimeOffReviewController;
import ips103.app.presentation.swing.workteam.form.CreateWorkTeamController;

/**
 * Controller of the development hub: it opens the feature chosen in the window,
 * and creates and fills the database it works over.
 */
public final class DevelopmentHubController {
    private final ViewChain chain;
    private final CompositionRoot root;
    private final DevelopmentHubView view;
    private final UserPickerController picker;

    /**
     * Creates the controller and wires the launch button, the clock section and
     * the database section of the window.
     *
     * @param chain chain of views the window belongs to.
     * @param root  composition root of the application: the use cases, the session
     *              and the clock of the window.
     * @param view  window that chooses the feature.
     */
    public DevelopmentHubController(ViewChain chain, CompositionRoot root, DevelopmentHubView view) {
        assert chain != null : "the chain cannot be null";
        assert root != null : "the root cannot be null";
        assert view != null : "view cannot be null";

        this.chain = chain;
        this.root = root;
        this.view = view;
        view.setLaunchAction(this::launch);
        view.setClockApplyAction(this::applyClock);
        view.setClockResetAction(this::resetClock);
        view.setClockSpoofAction(this::toggleClock);
        view.setDatabaseCreateAction(this::createDatabase);
        view.setDatabaseDataAction(this::loadData);
        view.setDatabaseDemoAction(this::loadDemo);
        this.picker = new UserPickerController(root, view.userPicker(), this::reload);
        reload();
    }

    /**
     * Tells the window whether there is a session, and offers the features its
     * permissions let it launch.
     */
    private void reload() {
        view.setSessionStarted(root.session.user().isPresent());
        view.setFeatures(DevelopmentFeature.availableTo(root.authorization::has));
    }

    /** Creates the schema of the database, which leaves it without rows. */
    private void createDatabase() {
        runDatabase(root::createDatabase);
    }

    /** Loads the sample data of the database. */
    private void loadData() {
        runDatabase(root::loadData);
    }

    /** Loads the demo data of the database in the scenario the hub asks for. */
    private void loadDemo(ips103.app.DemoScenario scenario) {
        runDatabase(() -> root.loadDemo(scenario));
    }

    /**
     * Runs an operation over the database and shows what it leaves behind: the
     * schema is in place from then on, and the data the session was started with
     * is replaced by the operation, so the session does not survive it.
     *
     * @param operation operation that creates or fills the database.
     */
    private void runDatabase(Runnable operation) {
        try {
            operation.run();
        } catch (UnexpectedException error) {
            view.showDatabaseError(error.getMessage());
            return;
        }
        view.clearDatabaseMessage();
        view.setDatabaseCreated(true);
        picker.refresh();
        reload();
    }

    /**
     * Applies the date, the time and the freeze flag of the window to the clock.
     */
    private void applyClock() {
        if (!view.isClockSpoofed())
            return;
        LocalDate date = view.clockDate();
        LocalTime time = view.clockTime();
        if (date == null || time == null)
            return;
        LocalDateTime dateTime = LocalDateTime.of(date, time);
        ZoneId zone = ZoneId.systemDefault();

        if (view.isClockFrozen())
            root.clock.set(dateTime, zone);
        else
            root.clock.runFrom(dateTime.atZone(zone).toInstant());
    }

    /** Puts the clock section back to the system time and unfreezes the clock. */
    private void resetClock() {
        view.setClockToSystemTime();
        root.clock.reset();
    }

    /**
     * Applies the values of the clock section when the clock is spoofed, and leaves
     * it at the system time when it is not.
     */
    private void toggleClock() {
        if (view.isClockSpoofed())
            applyClock();
        else
            resetClock();
    }

    private void launch() {
        view.selectedFeature().ifPresent(this::open);
    }

    private void open(DevelopmentFeature feature) {
        switch (feature) {
            case EMPLOYEE_LIST -> EmployeeListController.open(chain, root);
            case EMPLOYEE_FORM -> openTheForm();
            case TICKETS -> TicketsController.open(chain, root);
            case LATEST_TICKETS -> LatestTicketsController.open(chain, root);
            case POOL_MONITORING -> PoolListController.open(chain, root);
            case TIME_OFF_REQUESTS -> TimeOffRequestView.open(chain, root.timeOffRequests,  root.employees, root.clock);
            case TIME_OFF_REVIEW -> TimeOffReviewController.open(chain, root);
            case CREATE_WORK_TEAM -> CreateWorkTeamController.open(chain, root);
            case BOOKINGS -> BookingController.open(chain, root);
            case PASSES -> PassesController.open(chain, root);
            case FACILITY_MAP -> FacilityMapController.open(chain, root);
            case STAFF_AVAILABILITY -> StaffAvailabilityController.open(chain, root);
            case RECEIPTS -> ReceiptsController.open(chain, root);
            case CREATE_COURSE -> CreateCourseController.open(chain, root);
            case MEMBER_COURSES -> MemberCoursesController.open(chain, root);
            case CLUB_DASHBOARD -> ClubDashboardController.open(chain, root);
            case MY_DATA -> MyDataController.open(chain, root);
            case PERSONAL_DATA_REQUESTS -> PersonalDataRequestsController.open(chain, root);
            case PROCESSING_RECORD -> ProcessingRecordController.open(chain, root);
        }
    }

    /**
     * Opens the form of a new employee. It does not block the hub: the hub is a
     * tool
     * of development, not a view of the application.
     *
     * @return the window that was opened.
     */
    private EmployeeFormView openTheForm() {
        return EmployeeFormController.open(chain, root, new EmployeeFormViewModel(), saved -> {
        }, false);
    }
}
