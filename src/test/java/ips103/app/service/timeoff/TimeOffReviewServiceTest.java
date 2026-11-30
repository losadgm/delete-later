package ips103.app.service.timeoff;

import static org.junit.jupiter.api.Assertions.*;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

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
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.BusinessException;

class TimeOffReviewServiceTest {
    private InMemoryUnitOfWork work;
    private CompositionRoot root;
    private Employee employee;

    @BeforeEach
    void setUp() {
        work = new InMemoryUnitOfWork();
        root = new CompositionRoot(new InMemoryCommandExecutor(work));
        var periods = List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY, DayOfWeek.FRIDAY).stream()
                .map(day -> new WorkPeriod(0, 0, 0, day, LocalTime.of(8, 0), LocalTime.of(16, 0))).toList();
        var schedule = work.forSchedules().save(new Schedule(0, 0, WorkdayType.FULL_TIME, periods));
        long team = work.forWorkTeams().create("Review team");
        work.forEmployees().save(new Employee(0, 0, "44444444A", "Backup", "Employee",
                "backup@example.com", "Street", "", schedule.getId(), team, true, 0, 0));
        employee = work.forEmployees().save(new Employee(0, 0, "22222222J", "Ada", "Employee",
                "ada@example.com", "Street 1", "", schedule.getId(), team, true, 0, 0));
    }

    @Test
    void administratorWithoutEmployeeCanReviewAllEmployees() throws Exception {
        var first = request(LeaveRequestType.PERSONAL);
        var other = work.forEmployees().save(new Employee(0, 0, "33333333P", "Grace", "Hopper",
                "grace@example.com", "Street 2", "", employee.getScheduleId(), null, true, 0, 0));
        var second = work.forLeaveRequests().save(new LeaveRequest(0, 0, other.getId(),
                first.getStartDate().plusDays(1), first.getEndDate().plusDays(1),
                LeaveRequestStatus.PENDING, LeaveRequestType.VACATION));
        loginAdmin();

        var queue = root.timeOffReviews.requests();
        assertEquals(List.of(second.getId(), first.getId()), queue.stream().map(LeaveRequest::getId).toList());
        assertEquals(List.of("Grace", "Ada"), queue.stream().map(LeaveRequest::getEmployeeName).toList());
        root.timeOffReviews.grantRequest(first.getId(), first.getVersion());
        root.timeOffReviews.denyRequest(second.getId(), second.getVersion());
        assertEquals(List.of(LeaveRequestStatus.DENIED, LeaveRequestStatus.APPROVED),
                root.timeOffReviews.requests().stream().map(LeaveRequest::getStatus).toList());
        assertEquals(LeaveRequestStatus.APPROVED, work.forLeaveRequests().findByEmployee(employee.getId()).get(0).getStatus());
        assertEquals(LeaveRequestStatus.DENIED, work.forLeaveRequests().findByEmployee(other.getId()).get(0).getStatus());
    }

    @ParameterizedTest
    @EnumSource(LeaveRequestType.class)
    void decisionsUpdateEmployeeHistoryAndCrossYearBalances(LeaveRequestType type) throws Exception {
        var request = request(type);
        loginEmployee(Role.OPERATOR);
        for (int year : new int[] { 2026, 2027 })
            assertEquals(type.daysPerYear() - 2, root.timeOffRequests.remainingDays(employee.getId(), year, type));

        loginAdmin();
        root.timeOffReviews.grantRequest(request.getId(), request.getVersion());
        assertEquals(LeaveRequestStatus.APPROVED, root.timeOffReviews.requests().get(0).getStatus());
        loginEmployee(Role.OPERATOR);
        var granted = root.timeOffRequests.requestsOf(employee.getId()).get(0);
        assertEquals(LeaveRequestStatus.APPROVED, granted.getStatus());
        assertEquals(request.getVersion() + 1, granted.getVersion());
        for (int year : new int[] { 2026, 2027 })
            assertEquals(type.daysPerYear() - 2, root.timeOffRequests.remainingDays(employee.getId(), year, type));
        assertConflict(() -> root.timeOffRequests.cancelRequest(employee.getId(), granted.getId(), granted.getVersion()));

        var denied = work.forLeaveRequests().save(new LeaveRequest(0, 0, employee.getId(),
                LocalDate.of(2026, 12, 28), LocalDate.of(2026, 12, 28), LeaveRequestStatus.PENDING, type));
        assertEquals(type.daysPerYear() - 3, root.timeOffRequests.remainingDays(employee.getId(), 2026, type));
        loginAdmin();
        root.timeOffReviews.denyRequest(denied.getId(), denied.getVersion());
        loginEmployee(Role.OPERATOR);
        assertEquals(2, root.timeOffRequests.requestsOf(employee.getId()).size());
        assertEquals(LeaveRequestStatus.DENIED, root.timeOffRequests.requestsOf(employee.getId()).get(1).getStatus());
        assertEquals(type.daysPerYear() - 2, root.timeOffRequests.remainingDays(employee.getId(), 2026, type));
        var otherType = type == LeaveRequestType.PERSONAL ? LeaveRequestType.VACATION : LeaveRequestType.PERSONAL;
        assertEquals(otherType.daysPerYear(), root.timeOffRequests.remainingDays(employee.getId(), 2026, otherType));
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = { "MEMBER", "OPERATOR" })
    void deniesReviewOperationsToOtherRolesWithoutChangingRequests(Role role) {
        var request = request(LeaveRequestType.PERSONAL);
        loginEmployee(role);
        assertReviewDenied(request, AccessDeniedException.Reason.NOT_GRANTED);
        assertEquals(request, work.forLeaveRequests().findByEmployee(employee.getId()).get(0));
    }

    @Test
    void deniesReviewWithoutSessionAndAfterLogoutOrRoleSwitch() throws Exception {
        var request = request(LeaveRequestType.PERSONAL);
        assertReviewDenied(request, AccessDeniedException.Reason.NO_SESSION);
        loginAdmin();
        assertEquals(1, root.timeOffReviews.requests().size());
        loginEmployee(Role.OPERATOR);
        assertReviewDenied(request, AccessDeniedException.Reason.NOT_GRANTED);
        root.session.logout();
        assertReviewDenied(request, AccessDeniedException.Reason.NO_SESSION);
        assertEquals(request, work.forLeaveRequests().findByEmployee(employee.getId()).get(0));
    }

    @Test
    void staleRepeatedMissingAndCancelledDecisionsReturnBusinessConflict() throws Exception {
        var request = request(LeaveRequestType.PERSONAL);
        loginAdmin();
        assertConflict(() -> root.timeOffReviews.grantRequest(request.getId(), request.getVersion() + 1));
        assertConflict(() -> root.timeOffReviews.denyRequest(Long.MAX_VALUE, 1));
        assertEquals(1, root.timeOffReviews.requests().size());
        root.timeOffReviews.denyRequest(request.getId(), request.getVersion());
        assertConflict(() -> root.timeOffReviews.grantRequest(request.getId(), request.getVersion()));
        assertConflict(() -> root.timeOffReviews.denyRequest(request.getId(), request.getVersion() + 1));
        assertEquals(LeaveRequestStatus.DENIED, work.forLeaveRequests().findByEmployee(employee.getId()).get(0).getStatus());

        var cancelled = request(LeaveRequestType.VACATION);
        loginEmployee(Role.OPERATOR);
        root.timeOffRequests.cancelRequest(employee.getId(), cancelled.getId(), cancelled.getVersion());
        loginAdmin();
        assertConflict(() -> root.timeOffReviews.grantRequest(cancelled.getId(), cancelled.getVersion()));
        assertConflict(() -> root.timeOffReviews.denyRequest(cancelled.getId(), cancelled.getVersion()));
        assertEquals(1, root.timeOffReviews.requests().size());
        assertEquals(LeaveRequestStatus.DENIED, root.timeOffReviews.requests().get(0).getStatus());
    }

    @Test
    void administratorReviewDoesNotGrantAccessToAnotherEmployeesOwnOperations() {
        request(LeaveRequestType.PERSONAL);
        root.session.login(Principal.fromEmployee(new User(500, 1, 0, "admin", Role.ADMIN), employee.getId() + 1));
        assertThrows(AccessDeniedException.class, () -> root.timeOffRequests.requestsOf(employee.getId()));
        assertThrows(AccessDeniedException.class,
                () -> root.timeOffRequests.remainingDays(employee.getId(), 2026, LeaveRequestType.PERSONAL));
        assertThrows(AccessDeniedException.class, () -> root.timeOffRequests.cancelRequest(employee.getId(), 1, 1));
    }

    private void assertReviewDenied(LeaveRequest request, AccessDeniedException.Reason reason) {
        assertEquals(reason, assertThrows(AccessDeniedException.class, () -> root.timeOffReviews.requests()).reason());
        assertEquals(reason, assertThrows(AccessDeniedException.class,
                () -> root.timeOffReviews.previewGrant(request.getId(), request.getVersion())).reason());
        assertEquals(reason, assertThrows(AccessDeniedException.class,
                () -> root.timeOffReviews.grantRequest(request.getId(), request.getVersion())).reason());
        assertEquals(reason, assertThrows(AccessDeniedException.class,
                () -> root.timeOffReviews.denyRequest(request.getId(), request.getVersion())).reason());
    }

    private void assertConflict(org.junit.jupiter.api.function.Executable action) {
        var error = assertThrows(BusinessException.class, action);
        assertEquals(List.of("timeOff.request.missing"), error.validation().orElseThrow()
                .errors().stream().map(rule -> rule.code()).toList());
    }

    private LeaveRequest request(LeaveRequestType type) {
        return work.forLeaveRequests().save(new LeaveRequest(0, 0, employee.getId(), LocalDate.of(2026, 12, 30),
                LocalDate.of(2027, 1, 4), LeaveRequestStatus.PENDING, type));
    }

    private void loginAdmin() {
        root.session.login(new Principal(new User(500, 1, 0, "admin", Role.ADMIN), Set.of()));
    }

    private void loginEmployee(Role role) {
        root.session.login(Principal.fromEmployee(new User(600, 1, employee.getPersonId(), "employee", role), employee.getId()));
    }
}
