package ips103.app.service.timeoff;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.entity.WorkPeriod;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.domain.value.LeaveRequestType;
import ips103.app.domain.value.WorkdayType;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.SqlCommandExecutor;
import ips103.app.persistence.sql.impl.utils.Database;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;

/** Exercises real transactions and independent administrator/employee sessions on SQLite. */
class TimeOffReviewIntegrationTest {
    @TempDir
    Path temporary;
    private Database database;
    private Employee employee;

    @BeforeEach
    void setUp() throws Exception {
        String url = "jdbc:sqlite:" + temporary.resolve("review.db");
        database = new Database() {
            @Override
            public Connection getConnection() {
                try {
                    var connection = DriverManager.getConnection(url);
                    try (var statement = connection.createStatement()) {
                        statement.execute("PRAGMA foreign_keys = ON");
                        statement.execute("PRAGMA busy_timeout = 5000");
                    }
                    return connection;
                } catch (SQLException error) {
                    throw new PersistenceException("Cannot open review database", error);
                }
            }
        };
        database.createDatabase();
        employee = new SqlCommandExecutor(database).execute(work -> {
            var periods = List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                    DayOfWeek.THURSDAY, DayOfWeek.FRIDAY).stream()
                    .map(day -> new WorkPeriod(0, 0, 0, day, LocalTime.of(8, 0), LocalTime.of(16, 0))).toList();
            var schedule = work.forSchedules().save(new Schedule(0, 0, WorkdayType.FULL_TIME, periods));
            long team = work.forWorkTeams().create("Review test team");
            var owner = work.forEmployees().save(new Employee(0, 0, "22222222J", "Ada", "Employee",
                    "ada@example.com", "Street 1", "", schedule.getId(), team, true, 0, 0));
            work.forEmployees().save(new Employee(0, 0, "33333333P", "Grace", "Hopper",
                    "grace@example.com", "Street 2", "", schedule.getId(), team, true, 0, 0));
            return owner;
        });
    }

    @ParameterizedTest
    @MethodSource("decisions")
    void decisionsSurviveReopeningAndUpdateHistoryAndYearlyBalances(LeaveRequestType type,
            LeaveRequestStatus decision) throws Exception {
        var owner = employeeSession();
        var request = submit(owner, type);
        var admin = adminSession();
        var queue = admin.timeOffReviews.requests();
        assertEquals(1, queue.size());
        assertEquals("Ada", queue.get(0).getEmployeeName());
        assertEquals(type, queue.get(0).getType());
        decide(admin, request, decision);

        assertEquals(decision, adminSession().timeOffReviews.requests().get(0).getStatus());
        var reopened = employeeSession();
        var history = reopened.timeOffRequests.requestsOf(employee.getId());
        assertEquals(1, history.size());
        assertEquals(new LeaveRequest(request.getId(), request.getVersion() + 1, employee.getId(),
                request.getStartDate(), request.getEndDate(), decision, type), history.get(0));
        for (int year : new int[] { 2026, 2027 }) {
            int expected = type.daysPerYear() - (decision == LeaveRequestStatus.APPROVED ? 2 : 0);
            assertEquals(expected, reopened.timeOffRequests.remainingDays(employee.getId(), year, type));
            var other = type == LeaveRequestType.PERSONAL ? LeaveRequestType.VACATION : LeaveRequestType.PERSONAL;
            assertEquals(other.daysPerYear(), reopened.timeOffRequests.remainingDays(employee.getId(), year, other));
        }
        assertConflict(() -> reopened.timeOffRequests.cancelRequest(employee.getId(), request.getId(), history.get(0).getVersion()));
    }

    @Test
    void competingAdministratorsCommitOnlyOneDecision() throws Exception {
        var request = submit(employeeSession(), LeaveRequestType.VACATION);
        var first = adminSession();
        var second = adminSession();
        assertEquals(first.timeOffReviews.requests(), second.timeOffReviews.requests());
        var results = race(() -> decide(first, request, LeaveRequestStatus.APPROVED),
                () -> decide(second, request, LeaveRequestStatus.DENIED));
        assertEquals(1, results.stream().filter(Boolean::booleanValue).count());
        var stored = employeeSession().timeOffRequests.requestsOf(employee.getId()).get(0);
        assertEquals(results.get(0) ? LeaveRequestStatus.APPROVED : LeaveRequestStatus.DENIED, stored.getStatus());
        assertEquals(2, stored.getVersion());
        assertEquals(stored.getStatus(), adminSession().timeOffReviews.requests().get(0).getStatus());
    }

    @ParameterizedTest
    @EnumSource(value = LeaveRequestStatus.class, names = { "APPROVED", "DENIED" })
    void decisionAndCancellationAcrossConnectionsHaveExactlyOneWinner(LeaveRequestStatus decision) throws Exception {
        var owner = employeeSession();
        var request = submit(owner, LeaveRequestType.PERSONAL);
        var admin = adminSession();
        var results = race(() -> decide(admin, request, decision),
                () -> owner.timeOffRequests.cancelRequest(employee.getId(), request.getId(), request.getVersion()));
        assertEquals(1, results.stream().filter(Boolean::booleanValue).count());
        var history = employeeSession().timeOffRequests.requestsOf(employee.getId());
        if (results.get(0)) {
            assertEquals(1, history.size());
            assertEquals(decision, history.get(0).getStatus());
            assertEquals(2, history.get(0).getVersion());
        } else {
            assertTrue(history.isEmpty());
        }
        var adminHistory = adminSession().timeOffReviews.requests();
        assertEquals(history.size(), adminHistory.size());
        if (!adminHistory.isEmpty())
            assertEquals(decision, adminHistory.get(0).getStatus());
    }

    @Test
    void failedDatabaseUpdateRollsBackAndCanBeRetried() throws Exception {
        var request = submit(employeeSession(), LeaveRequestType.PERSONAL);
        var admin = adminSession();
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.execute("CREATE TRIGGER rejectDecision BEFORE UPDATE ON LeaveRequests "
                    + "BEGIN SELECT RAISE(ABORT, 'Simulated update failure'); END");
        }
        assertThrows(UnexpectedException.class, () -> decide(admin, request, LeaveRequestStatus.APPROVED));
        assertEquals(request, employeeSession().timeOffRequests.requestsOf(employee.getId()).get(0));
        assertEquals(1, adminSession().timeOffReviews.requests().size());
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.execute("DROP TRIGGER rejectDecision");
        }
        decide(admin, request, LeaveRequestStatus.APPROVED);
        assertEquals(LeaveRequestStatus.APPROVED,
                employeeSession().timeOffRequests.requestsOf(employee.getId()).get(0).getStatus());
    }

    @Test
    void previewIsReadOnlyAndGrantDeniesPartialOverlapsAcrossCategories() throws Exception {
        var first = submit(employeeSession(), LeaveRequestType.VACATION);
        var second = teammateRequest(first.getStartDate().plusDays(1), first.getEndDate().plusDays(1));
        var admin = adminSession();
        assertEquals(List.of(second.getId()), admin.timeOffReviews.previewGrant(first.getId(), 1)
                .stream().map(LeaveRequest::getId).toList());
        assertTrue(admin.timeOffReviews.requests().stream().allMatch(r -> r.getStatus() == LeaveRequestStatus.PENDING));
        admin.timeOffReviews.grantRequest(first.getId(), 1);
        var stored = adminSession().timeOffReviews.requests();
        assertEquals(LeaveRequestStatus.APPROVED, stored.stream().filter(r -> r.getId() == first.getId()).findFirst().orElseThrow().getStatus());
        var denied = stored.stream().filter(r -> r.getId() == second.getId()).findFirst().orElseThrow();
        assertEquals(LeaveRequestStatus.DENIED, denied.getStatus());
        assertEquals(2, denied.getVersion());
        assertConflict(() -> admin.timeOffReviews.grantRequest(second.getId(), 1));
        int usedDays = new SqlCommandExecutor(database).execute(work -> {
            var employee = work.forEmployees().findById(second.getEmployeeId()).orElseThrow();
            return ips103.app.domain.validation.TimeOffPolicy.usedDays(
                    work.forLeaveRequests().findByEmployee(employee.getId()),
                    work.forSchedules().findById(employee.getScheduleId()).orElseThrow(),
                    2026, LeaveRequestType.PERSONAL);
        });
        assertEquals(0, usedDays);
    }

    @Test
    void sufficientBackupAllowsBothApprovals() throws Exception {
        new SqlCommandExecutor(database).execute(work -> work.forEmployees().save(new Employee(0, 0,
                "44444444A", "Backup", "Employee", "backup@example.com", "Street", "",
                employee.getScheduleId(), employee.getWorkTeamId(), true, 0, 0)));
        var first = submit(employeeSession(), LeaveRequestType.VACATION);
        var second = teammateRequest(first.getStartDate(), first.getEndDate());
        var admin = adminSession();
        assertTrue(admin.timeOffReviews.previewGrant(first.getId(), 1).isEmpty());
        admin.timeOffReviews.grantRequest(first.getId(), 1);
        admin.timeOffReviews.grantRequest(second.getId(), 1);
        assertTrue(adminSession().timeOffReviews.requests().stream().allMatch(r -> r.getStatus() == LeaveRequestStatus.APPROVED));
    }

    @Test
    void nonOverlappingRequestStaysPending() throws Exception {
        var first = submit(employeeSession(), LeaveRequestType.VACATION);
        var second = teammateRequest(first.getEndDate().plusDays(1), first.getEndDate().plusDays(1));
        var admin = adminSession();
        admin.timeOffReviews.grantRequest(first.getId(), 1);
        assertEquals(LeaveRequestStatus.PENDING, admin.timeOffReviews.requests().stream()
                .filter(r -> r.getId() == second.getId()).findFirst().orElseThrow().getStatus());
    }

    @Test
    void failureDenyingConflictRollsBackTheGrantToo() throws Exception {
        var first = submit(employeeSession(), LeaveRequestType.VACATION);
        teammateRequest(first.getStartDate(), first.getEndDate());
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.execute("CREATE TRIGGER rejectAutomaticDenial BEFORE UPDATE ON LeaveRequests "
                    + "WHEN NEW.status = 'DENIED' BEGIN SELECT RAISE(ABORT, 'Simulated denial failure'); END");
        }
        assertThrows(UnexpectedException.class, () -> adminSession().timeOffReviews.grantRequest(first.getId(), 1));
        assertTrue(adminSession().timeOffReviews.requests().stream()
                .allMatch(r -> r.getStatus() == LeaveRequestStatus.PENDING && r.getVersion() == 1));
    }

    @Test
    void concurrentGrantsOfDifferentConflictingRequestsHaveOneWinner() throws Exception {
        var first = submit(employeeSession(), LeaveRequestType.VACATION);
        var second = teammateRequest(first.getStartDate(), first.getEndDate());
        var left = adminSession();
        var right = adminSession();
        var results = race(() -> left.timeOffReviews.grantRequest(first.getId(), 1),
                () -> right.timeOffReviews.grantRequest(second.getId(), 1));
        assertEquals(1, results.stream().filter(Boolean::booleanValue).count());
        var stored = adminSession().timeOffReviews.requests();
        assertEquals(1, stored.stream().filter(r -> r.getStatus() == LeaveRequestStatus.APPROVED).count());
        assertEquals(1, stored.stream().filter(r -> r.getStatus() == LeaveRequestStatus.DENIED).count());
    }

    @Test
    void approvalRechecksChangedSchedulesAndRollsBackWhenCoverageIsLost() throws Exception {
        var request = submit(employeeSession(), LeaveRequestType.VACATION);
        var admin = adminSession();
        assertTrue(admin.timeOffReviews.previewGrant(request.getId(), 1).isEmpty());
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.execute("UPDATE Employees SET active = 0 WHERE id <> " + employee.getId());
        }
        var error = assertThrows(BusinessException.class, () -> admin.timeOffReviews.grantRequest(request.getId(), 1));
        assertEquals("timeOff.coverage.uncovered", error.validation().orElseThrow().errors().get(0).code());
        assertEquals(LeaveRequestStatus.PENDING, admin.timeOffReviews.requests().get(0).getStatus());
    }

    @Test
    void changedConflictsRequireAnotherConfirmation() throws Exception {
        var first = submit(employeeSession(), LeaveRequestType.VACATION);
        var admin = adminSession();
        var preview = admin.timeOffReviews.previewGrant(first.getId(), 1);
        assertTrue(preview.isEmpty());
        var second = teammateRequest(first.getStartDate(), first.getEndDate());
        var error = assertThrows(BusinessException.class,
                () -> admin.timeOffReviews.grantRequest(first.getId(), 1, preview));
        assertEquals("timeOff.review.changed", error.validation().orElseThrow().errors().get(0).code());
        assertTrue(admin.timeOffReviews.requests().stream().allMatch(r -> r.getStatus() == LeaveRequestStatus.PENDING));
        var updated = admin.timeOffReviews.previewGrant(first.getId(), 1);
        assertEquals(List.of(second.getId()), updated.stream().map(LeaveRequest::getId).toList());
        admin.timeOffReviews.grantRequest(first.getId(), 1, updated);
        assertEquals(1, admin.timeOffReviews.requests().stream().filter(r -> r.getStatus() == LeaveRequestStatus.DENIED).count());
    }

    @Test
    void remainingEmployeeWithOnlyPartialShiftDoesNotPreventAutomaticDenial() throws Exception {
        new SqlCommandExecutor(database).execute(work -> {
            var periods = List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                    DayOfWeek.THURSDAY, DayOfWeek.FRIDAY).stream()
                    .map(day -> new WorkPeriod(0, 0, 0, day, LocalTime.of(8, 0), LocalTime.of(12, 0))).toList();
            var schedule = work.forSchedules().save(new Schedule(0, 0, WorkdayType.PART_TIME, periods));
            return work.forEmployees().save(new Employee(0, 0, "44444444A", "Morning", "Backup",
                    "backup@example.com", "Street", "", schedule.getId(), employee.getWorkTeamId(), true, 0, 0));
        });
        var first = submit(employeeSession(), LeaveRequestType.VACATION);
        var second = teammateRequest(first.getStartDate(), first.getEndDate());
        var admin = adminSession();
        assertEquals(List.of(second.getId()), admin.timeOffReviews.previewGrant(first.getId(), 1)
                .stream().map(LeaveRequest::getId).toList());
        admin.timeOffReviews.grantRequest(first.getId(), 1);
        assertEquals(LeaveRequestStatus.DENIED, admin.timeOffReviews.requests().stream()
                .filter(r -> r.getId() == second.getId()).findFirst().orElseThrow().getStatus());
    }

    @Test
    void sameDatesInAnotherTeamAreUnaffected() throws Exception {
        var first = submit(employeeSession(), LeaveRequestType.VACATION);
        var other = new SqlCommandExecutor(database).execute(work -> {
            long team = work.forWorkTeams().create("Other team");
            var owner = work.forEmployees().save(new Employee(0, 0, "44444444A", "Other", "Employee",
                    "other@example.com", "Street", "", employee.getScheduleId(), team, true, 0, 0));
            return work.forLeaveRequests().save(new LeaveRequest(0, 0, owner.getId(), first.getStartDate(),
                    first.getEndDate(), LeaveRequestStatus.PENDING, LeaveRequestType.VACATION));
        });
        var admin = adminSession();
        assertTrue(admin.timeOffReviews.previewGrant(first.getId(), 1).isEmpty());
        admin.timeOffReviews.grantRequest(first.getId(), 1);
        assertEquals(LeaveRequestStatus.PENDING, admin.timeOffReviews.requests().stream()
                .filter(r -> r.getId() == other.getId()).findFirst().orElseThrow().getStatus());
    }

    private LeaveRequest teammateRequest(LocalDate start, LocalDate end) throws Exception {
        var teammate = new SqlCommandExecutor(database).execute(work ->
                work.forEmployees().findByNif("33333333P").orElseThrow());
        var session = new CompositionRoot(new SqlCommandExecutor(database));
        session.session.login(Principal.fromEmployee(new User(601, 1, teammate.getPersonId(), "teammate", Role.OPERATOR), teammate.getId()));
        return session.timeOffRequests.requestTimeOff(teammate.getId(), start, end, LeaveRequestType.PERSONAL);
    }

    private static Stream<Arguments> decisions() {
        return Stream.of(LeaveRequestType.values()).flatMap(type ->
                Stream.of(LeaveRequestStatus.APPROVED, LeaveRequestStatus.DENIED).map(status -> Arguments.of(type, status)));
    }

    private CompositionRoot employeeSession() {
        var root = new CompositionRoot(new SqlCommandExecutor(database));
        root.session.login(Principal.fromEmployee(new User(600, 1, employee.getPersonId(), "employee", Role.OPERATOR), employee.getId()));
        return root;
    }

    private CompositionRoot adminSession() {
        var root = new CompositionRoot(new SqlCommandExecutor(database));
        root.session.login(new Principal(new User(500, 1, 0, "admin", Role.ADMIN), Set.of()));
        return root;
    }

    private LeaveRequest submit(CompositionRoot owner, LeaveRequestType type) throws BusinessException {
        return owner.timeOffRequests.requestTimeOff(employee.getId(), LocalDate.of(2026, 12, 30), LocalDate.of(2027, 1, 4), type);
    }

    private void decide(CompositionRoot root, LeaveRequest request, LeaveRequestStatus decision) throws BusinessException {
        if (decision == LeaveRequestStatus.APPROVED)
            root.timeOffReviews.grantRequest(request.getId(), request.getVersion());
        else
            root.timeOffReviews.denyRequest(request.getId(), request.getVersion());
    }

    private List<Boolean> race(Operation first, Operation second) throws Exception {
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var left = pool.submit(atOnce(first, ready, start));
            var right = pool.submit(atOnce(second, ready, start));
            assertTrue(ready.await(5, TimeUnit.SECONDS), "Both callers must be ready");
            start.countDown();
            return List.of(left.get(10, TimeUnit.SECONDS), right.get(10, TimeUnit.SECONDS));
        } finally {
            start.countDown();
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    private Callable<Boolean> atOnce(Operation operation, CountDownLatch ready, CountDownLatch start) {
        return () -> {
            ready.countDown();
            assertTrue(start.await(5, TimeUnit.SECONDS));
            try {
                operation.run();
                return true;
            } catch (BusinessException error) {
                assertConflictCode(error);
                return false;
            }
        };
    }

    private void assertConflict(Operation operation) {
        assertConflictCode(assertThrows(BusinessException.class, operation::run));
    }

    private void assertConflictCode(BusinessException error) {
        assertEquals(List.of("timeOff.request.missing"), error.validation().orElseThrow()
                .errors().stream().map(rule -> rule.code()).toList());
    }

    @FunctionalInterface
    private interface Operation {
        void run() throws BusinessException;
    }
}
