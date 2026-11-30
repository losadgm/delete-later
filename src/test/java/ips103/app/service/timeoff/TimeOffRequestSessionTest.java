package ips103.app.service.timeoff;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.WorkPeriod;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.domain.value.LeaveRequestType;
import ips103.app.domain.value.WorkdayType;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.BusinessException;

class TimeOffRequestSessionTest {
        private final LocalDate date = LocalDate.of(2026, 10, 19);
        private InMemoryUnitOfWork work;
        private CompositionRoot root;
        private Employee employee;

        @BeforeEach
        void setUp() {
                work = new InMemoryUnitOfWork();
                root = new CompositionRoot(new InMemoryCommandExecutor(work));
                employee = work.forEmployees().save(new Employee(0, 0, "22222222J", "Ada", "Admin",
                                "ada@example.com", "Street 1", "", 0, 1L, true, 0, 0));
        }

        @ParameterizedTest
        @EnumSource(value = Role.class, names = { "OPERATOR", "ADMIN" })
        void opensTheEmployeeLinkedToTheUserForEitherRole(Role role) throws Exception {
                root.session.login(Principal.fromEmployee(new User(500, 1, 0, "user", role), employee.getId()));

                assertEquals(employee.getId(), root.employees.currentEmployee().getId());
                assertTrue(root.timeOffRequests.requestsOf(employee.getId()).isEmpty());
        }

        @ParameterizedTest
        @EnumSource(value = Role.class, names = { "OPERATOR", "ADMIN" })
        void rejectsAnotherEmployeeForEveryOperationEvenForAdministrators(Role role) {
                root.session.login(Principal.fromEmployee(new User(500, 1, 0, "user", role), employee.getId()));
                long other = employee.getId() + 1;

                assertThrows(AccessDeniedException.class, () -> root.timeOffRequests.requestsOf(other));
                assertThrows(AccessDeniedException.class, () -> root.timeOffRequests.remainingDays(other, 2026, LeaveRequestType.VACATION));
                assertThrows(AccessDeniedException.class, () -> root.timeOffRequests.requestTimeOff(other, date, date, LeaveRequestType.VACATION));
                assertThrows(AccessDeniedException.class, () -> root.timeOffRequests.cancelRequest(other, 1, 1));
                for (LeaveRequestType type : LeaveRequestType.values()) {
                        assertThrows(AccessDeniedException.class,
                                        () -> root.timeOffRequests.remainingDays(other, 2026, type));
                        assertThrows(AccessDeniedException.class,
                                        () -> root.timeOffRequests.requestTimeOff(other, date, date, type));
                }
        }

        @Test
        void rejectsOpeningWithoutASession() {
                assertThrows(AccessDeniedException.class, () -> root.employees.currentEmployee());
        }

        @Test
        void rejectsAnOldWindowsEmployeeAfterSwitchingUsersOrSigningOut() {
                root.session.login(
                                Principal.fromEmployee(new User(500, 1, 0, "user", Role.OPERATOR), employee.getId()));
                root.session.login(Principal.fromEmployee(new User(600, 1, 0, "user", Role.OPERATOR),
                                employee.getId() + 1));
                assertThrows(AccessDeniedException.class, () -> root.timeOffRequests.requestsOf(employee.getId()));
                assertThrows(AccessDeniedException.class,
                                () -> root.timeOffRequests.requestTimeOff(employee.getId(), date, date, LeaveRequestType.VACATION));
                assertThrows(AccessDeniedException.class,
                                () -> root.timeOffRequests.cancelRequest(employee.getId(), 1, 1));

                root.session.logout();
                assertThrows(AccessDeniedException.class, () -> root.timeOffRequests.requestsOf(employee.getId()));
                assertThrows(AccessDeniedException.class,
                                () -> root.timeOffRequests.cancelRequest(employee.getId(), 1, 1));
        }

        @Test
        void cancelsOnlyTheSignedInEmployeesRequest() throws Exception {
                root.session.login(
                                Principal.fromEmployee(new User(500, 1, 0, "user", Role.OPERATOR), employee.getId()));
                var own = work.forLeaveRequests().save(new LeaveRequest(0, 0, employee.getId(), date, date,
                                LeaveRequestStatus.PENDING, LeaveRequestType.VACATION));
                var other = work.forLeaveRequests().save(new LeaveRequest(0, 0, employee.getId() + 1, date, date,
                                LeaveRequestStatus.PENDING, LeaveRequestType.VACATION));

                assertThrows(BusinessException.class,
                                () -> root.timeOffRequests.cancelRequest(employee.getId(), other.getId(),
                                                other.getVersion()));
                root.timeOffRequests.cancelRequest(employee.getId(), own.getId(), own.getVersion());
                assertTrue(root.timeOffRequests.requestsOf(employee.getId()).isEmpty());
                assertEquals(1, work.forLeaveRequests().findByEmployee(employee.getId() + 1).size());
        }

        @Test
        void rejectsAMissingOrInactiveEmployee() {
                root.session.login(Principal.fromEmployee(new User(500, 1, 0, "user", Role.OPERATOR),
                                employee.getId() + 1));
                assertThrows(BusinessException.class, () -> root.employees.currentEmployee());

                work.forEmployees().deactivate(employee);
                root.session.login(
                                Principal.fromEmployee(new User(500, 1, 0, "user", Role.OPERATOR), employee.getId()));
                assertThrows(BusinessException.class, () -> root.employees.currentEmployee());
        }

        @Test
        void deductsEveryNewSingleDayAndRangeWithoutReopening() throws Exception {
                prepareWorkTeam();
                root.timeOffRequests.requestTimeOff(employee.getId(), date, date, LeaveRequestType.VACATION);
                assertEquals(21, root.timeOffRequests.remainingDays(employee.getId(), 2026, LeaveRequestType.VACATION));
                root.timeOffRequests.requestTimeOff(employee.getId(), date.plusDays(1), date.plusDays(1), LeaveRequestType.VACATION);
                assertEquals(20, root.timeOffRequests.remainingDays(employee.getId(), 2026, LeaveRequestType.VACATION));
                root.timeOffRequests.requestTimeOff(employee.getId(), date.plusDays(2), date.plusDays(4), LeaveRequestType.VACATION);
                assertEquals(17, root.timeOffRequests.remainingDays(employee.getId(), 2026, LeaveRequestType.VACATION));
        }

        @Test
        void rejectsDuplicateAndPartiallyOverlappingRequestsWithoutChangingTheBalance() throws Exception {
                prepareWorkTeam();
                root.timeOffRequests.requestTimeOff(employee.getId(), date, date, LeaveRequestType.VACATION);

                assertThrows(BusinessException.class,
                                () -> root.timeOffRequests.requestTimeOff(employee.getId(), date, date, LeaveRequestType.VACATION));
                assertThrows(BusinessException.class,
                                () -> root.timeOffRequests.requestTimeOff(employee.getId(), date, date.plusDays(2), LeaveRequestType.VACATION));
                assertEquals(21, root.timeOffRequests.remainingDays(employee.getId(), 2026, LeaveRequestType.VACATION));
                assertEquals(1, root.timeOffRequests.requestsOf(employee.getId()).size());
        }

        @Test
        void deniedRequestsDoNotDeductDays() throws Exception {
                prepareWorkTeam();
                work.forLeaveRequests().save(new LeaveRequest(0, 0, employee.getId(), date, date.plusDays(1),
                                LeaveRequestStatus.DENIED, LeaveRequestType.VACATION));

                assertEquals(22, root.timeOffRequests.remainingDays(employee.getId(), 2026, LeaveRequestType.VACATION));
        }

        @Test
        void deniedTeammateRequestDoesNotBlockCoverage() throws Exception {
                prepareWorkTeam();
                long teammateId = work.forEmployees().findByNif("33333333P").orElseThrow().getId();
                work.forLeaveRequests().save(new LeaveRequest(0, 0, teammateId, date, date,
                                LeaveRequestStatus.DENIED, LeaveRequestType.VACATION));

                root.timeOffRequests.requestTimeOff(employee.getId(), date, date, LeaveRequestType.VACATION);

                assertEquals(21, root.timeOffRequests.remainingDays(employee.getId(), 2026, LeaveRequestType.VACATION));
        }

        @Test
        void pendingTeammateRequestAllowsCompetingSubmission() throws Exception {
                prepareWorkTeam();
                long teammateId = work.forEmployees().findByNif("33333333P").orElseThrow().getId();
                work.forLeaveRequests().save(new LeaveRequest(0, 0, teammateId, date, date,
                                LeaveRequestStatus.PENDING, LeaveRequestType.VACATION));

                root.timeOffRequests.requestTimeOff(employee.getId(), date, date, LeaveRequestType.VACATION);
                assertEquals(21, root.timeOffRequests.remainingDays(employee.getId(), 2026, LeaveRequestType.VACATION));
                assertEquals(1, root.timeOffRequests.requestsOf(employee.getId()).size());
        }

        @Test
        void reportsTheTeamRuleOnlyOnceWhenTheEmployeeHasNone() {
                employee.setWorkTeamId(null);
                work.forEmployees().update(employee);
                prepareWorkTeam();

                BusinessException error = assertThrows(BusinessException.class,
                                () -> root.timeOffRequests.requestTimeOff(employee.getId(), date, date, LeaveRequestType.VACATION));

                assertEquals(List.of("timeOff.team.required"),
                                error.validation().orElseThrow().errors().stream().map(rule -> rule.code()).toList());
        }

        @ParameterizedTest
        @EnumSource(LeaveRequestType.class)
        void keepsSingleDaysAndRangesInTheirOwnBalance(LeaveRequestType type) throws Exception {
                prepareWorkTeam();
                LeaveRequestType other = otherType(type);
                assertEquals(type.daysPerYear(), root.timeOffRequests.remainingDays(employee.getId(), 2026, type));
                var single = root.timeOffRequests.requestTimeOff(employee.getId(), date, date, type);
                var range = root.timeOffRequests.requestTimeOff(employee.getId(), date.plusDays(3), date.plusDays(7), type);

                assertEquals(type, single.getType());
                assertEquals(type, range.getType());
                assertEquals(type.daysPerYear() - 4, root.timeOffRequests.remainingDays(employee.getId(), 2026, type));
                assertEquals(other.daysPerYear(), root.timeOffRequests.remainingDays(employee.getId(), 2026, other));
        }

        @ParameterizedTest
        @EnumSource(LeaveRequestType.class)
        void enforcesEachLimitAndRestoresOnlyTheCancelledCategory(LeaveRequestType type) throws Exception {
                prepareWorkTeam();
                int allowance = type == LeaveRequestType.PERSONAL ? 10 : 22;
                LocalDate lastDay = workingDay(date, allowance);
                var request = root.timeOffRequests.requestTimeOff(employee.getId(), date, lastDay, type);
                assertEquals(0, root.timeOffRequests.remainingDays(employee.getId(), 2026, type));
                LocalDate next = workingDay(date, allowance + 1);

                BusinessException error = assertThrows(BusinessException.class,
                                () -> root.timeOffRequests.requestTimeOff(employee.getId(), next, next, type));
                assertEquals(List.of("timeOff.allowance.exceeded"), error.validation().orElseThrow()
                                .errors().stream().map(rule -> rule.code()).toList());
                assertEquals(1, root.timeOffRequests.requestsOf(employee.getId()).size());

                LeaveRequestType other = otherType(type);
                root.timeOffRequests.requestTimeOff(employee.getId(), next, next, other);
                root.timeOffRequests.cancelRequest(employee.getId(), request.getId(), request.getVersion());
                assertEquals(allowance, root.timeOffRequests.remainingDays(employee.getId(), 2026, type));
                assertEquals(other.daysPerYear() - 1, root.timeOffRequests.remainingDays(employee.getId(), 2026, other));
        }

        @ParameterizedTest
        @EnumSource(LeaveRequestType.class)
        void countsApprovedAndPendingButIgnoresDeniedRequests(LeaveRequestType type) throws Exception {
                prepareWorkTeam();
                work.forLeaveRequests().save(new LeaveRequest(0, 0, employee.getId(), date, date,
                                LeaveRequestStatus.APPROVED, type));
                work.forLeaveRequests().save(new LeaveRequest(0, 0, employee.getId(), date.plusDays(1), date.plusDays(1),
                                LeaveRequestStatus.DENIED, type));
                root.timeOffRequests.requestTimeOff(employee.getId(), date.plusDays(1), date.plusDays(1), type);
                assertEquals(type.daysPerYear() - 2, root.timeOffRequests.remainingDays(employee.getId(), 2026, type));
                assertEquals(otherType(type).daysPerYear(),
                                root.timeOffRequests.remainingDays(employee.getId(), 2026, otherType(type)));
        }

        @ParameterizedTest
        @EnumSource(LeaveRequestType.class)
        void preventsOverlapsAcrossCategories(LeaveRequestType type) throws Exception {
                prepareWorkTeam();
                root.timeOffRequests.requestTimeOff(employee.getId(), date, date.plusDays(2), type);
                BusinessException error = assertThrows(BusinessException.class,
                                () -> root.timeOffRequests.requestTimeOff(employee.getId(), date.plusDays(2),
                                                date.plusDays(4), otherType(type)));
                assertEquals(List.of("timeOff.overlap"), error.validation().orElseThrow()
                                .errors().stream().map(rule -> rule.code()).toList());
                assertEquals(otherType(type).daysPerYear(),
                                root.timeOffRequests.remainingDays(employee.getId(), 2026, otherType(type)));
        }

        @ParameterizedTest
        @EnumSource(LeaveRequestType.class)
        void approvedTeammateAbsencesBlockCoverageAcrossCategories(LeaveRequestType type) throws Exception {
                prepareWorkTeam();
                long teammateId = work.forEmployees().findByNif("33333333P").orElseThrow().getId();
                work.forLeaveRequests().save(new LeaveRequest(0, 0, teammateId, date, date,
                                LeaveRequestStatus.APPROVED, otherType(type)));
                BusinessException error = assertThrows(BusinessException.class,
                                () -> root.timeOffRequests.requestTimeOff(employee.getId(), date, date, type));
                assertEquals(List.of("timeOff.coverage.uncovered"), error.validation().orElseThrow()
                                .errors().stream().map(rule -> rule.code()).toList());
                assertEquals(type.daysPerYear(), root.timeOffRequests.remainingDays(employee.getId(), 2026, type));
        }

        @ParameterizedTest
        @EnumSource(LeaveRequestType.class)
        void splitsCrossYearRangesAndCancellationByCalendarYear(LeaveRequestType type) throws Exception {
                prepareWorkTeam();
                var request = root.timeOffRequests.requestTimeOff(employee.getId(), LocalDate.of(2026, 12, 30),
                                LocalDate.of(2027, 1, 4), type);
                assertEquals(type.daysPerYear() - 2, root.timeOffRequests.remainingDays(employee.getId(), 2026, type));
                assertEquals(type.daysPerYear() - 2, root.timeOffRequests.remainingDays(employee.getId(), 2027, type));
                root.timeOffRequests.cancelRequest(employee.getId(), request.getId(), request.getVersion());
                assertEquals(type.daysPerYear(), root.timeOffRequests.remainingDays(employee.getId(), 2026, type));
                assertEquals(type.daysPerYear(), root.timeOffRequests.remainingDays(employee.getId(), 2027, type));
        }

        @ParameterizedTest
        @EnumSource(LeaveRequestType.class)
        void rejectsCrossYearRangeWhenEitherYearsAllowanceIsExceeded(LeaveRequestType type) throws Exception {
                prepareWorkTeam();
                for (int year : new int[] { 2026, 2027 }) {
                        LocalDate start = LocalDate.of(year, 6, 1);
                        var taken = work.forLeaveRequests().save(new LeaveRequest(0, 0, employee.getId(), start,
                                        workingDay(start, type.daysPerYear() - 1), LeaveRequestStatus.PENDING, type));
                        BusinessException error = assertThrows(BusinessException.class,
                                        () -> root.timeOffRequests.requestTimeOff(employee.getId(), LocalDate.of(2026, 12, 30),
                                                        LocalDate.of(2027, 1, 4), type));
                        assertEquals(List.of("timeOff.allowance.exceeded"), error.validation().orElseThrow()
                                        .errors().stream().map(rule -> rule.code()).toList());
                        assertEquals(1, root.timeOffRequests.requestsOf(employee.getId()).size());
                        // Remove this fixture so the next iteration isolates the other year's limit.
                        root.timeOffRequests.cancelRequest(employee.getId(), taken.getId(), taken.getVersion());
                }
        }

        private static LeaveRequestType otherType(LeaveRequestType type) {
                return type == LeaveRequestType.PERSONAL ? LeaveRequestType.VACATION : LeaveRequestType.PERSONAL;
        }

        @ParameterizedTest
        @EnumSource(LeaveRequestType.class)
        void clampsHistoricalOveruseToZeroWithoutAffectingTheOtherCategory(LeaveRequestType type) throws Exception {
                prepareWorkTeam();
                work.forLeaveRequests().save(new LeaveRequest(0, 0, employee.getId(), date,
                                workingDay(date, type.daysPerYear() + 1), LeaveRequestStatus.APPROVED, type));
                assertEquals(0, root.timeOffRequests.remainingDays(employee.getId(), 2026, type));
                assertEquals(otherType(type).daysPerYear(),
                                root.timeOffRequests.remainingDays(employee.getId(), 2026, otherType(type)));
        }

        @ParameterizedTest
        @EnumSource(LeaveRequestType.class)
        void categoryOperationsRequireASession(LeaveRequestType type) {
                assertThrows(AccessDeniedException.class,
                                () -> root.timeOffRequests.remainingDays(employee.getId(), 2026, type));
                assertThrows(AccessDeniedException.class,
                                () -> root.timeOffRequests.requestTimeOff(employee.getId(), date, date, type));
        }

        private static LocalDate workingDay(LocalDate start, int count) {
                return start.datesUntil(start.plusDays(100))
                                .filter(day -> day.getDayOfWeek().getValue() <= 5)
                                .skip(count - 1).findFirst().orElseThrow();
        }

        private void prepareWorkTeam() {
                List<WorkPeriod> periods = List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                                DayOfWeek.THURSDAY, DayOfWeek.FRIDAY).stream()
                                .map(day -> new WorkPeriod(0, 0, 0, day, LocalTime.of(8, 0), LocalTime.of(16, 0)))
                                .toList();
                Schedule schedule = work.forSchedules().save(new Schedule(0, 0, WorkdayType.FULL_TIME, periods));
                employee.setScheduleId(schedule.getId());
                work.forEmployees().update(employee);
                work.forEmployees().save(new Employee(0, 0, "33333333P", "Grace", "Hopper",
                                "grace@example.com", "Street 2", "", schedule.getId(), 1L, true, 0, 0));
                root.session.login(
                                Principal.fromEmployee(new User(500, 1, 0, "user", Role.OPERATOR), employee.getId()));
        }
}
