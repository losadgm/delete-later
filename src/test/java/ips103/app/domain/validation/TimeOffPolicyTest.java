package ips103.app.domain.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.entity.WorkPeriod;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.domain.value.LeaveRequestType;
import ips103.app.domain.value.WorkdayType;

/**
 * Unit tests of the PTO rules.
 */
class TimeOffPolicyTest {
    private static final LocalDate MONDAY = LocalDate.of(2026, 10, 19);
    private static final LocalTime EIGHT = LocalTime.of(8, 0);
    private static final LocalTime SIXTEEN = LocalTime.of(16, 0);

    @Test
    void returnsOnlyTheWorkingDaysOfTheRange() {
        assertEquals(List.of(MONDAY.plusDays(4)),
                policy(teamEmployee(), MONDAY.plusDays(4), MONDAY.plusDays(6)).requestedDays(),
                "from Friday to Sunday, only Friday is a working day");
    }

    @Test
    void countsOnlyWorkingDaysOfRequestsThatAreNotDenied() {
        List<LeaveRequest> requests = List.of(
                new LeaveRequest(1, 1, 4, MONDAY, MONDAY.plusDays(2), LeaveRequestStatus.PENDING, LeaveRequestType.VACATION),
                new LeaveRequest(2, 1, 4, MONDAY.plusDays(7), MONDAY.plusDays(8), LeaveRequestStatus.DENIED, LeaveRequestType.VACATION));

        assertEquals(3, TimeOffPolicy.usedDays(requests, schedule(EIGHT, SIXTEEN), 2026, LeaveRequestType.VACATION));
    }

    @Test
    void rejectsARangeWithoutWorkingDays() {
        TimeOffPolicy policy = policy(teamEmployee(), MONDAY.plusDays(5), MONDAY.plusDays(6));

        assertTrue(policy.requestedDays().isEmpty());
        assertEquals(List.of("timeOff.days.empty"), codes(policy.validate()));
    }

    @Test
    void acceptsDaysWithoutAnotherRequest() {
        assertTrue(policy(teamEmployee(), MONDAY, MONDAY).validate().isValid());
    }

    @Test
    void ignoresDeniedRequestsWhenCheckingTheOverlap() {
        TimeOffPolicy denied = policy(teamEmployee(), MONDAY, MONDAY,
                List.of(new LeaveRequest(1, 1, 4, MONDAY, MONDAY, LeaveRequestStatus.DENIED, LeaveRequestType.VACATION)),
                Map.of(7L, schedule(EIGHT, SIXTEEN)), Map.of());

        assertFalse(codes(denied.validate()).contains("timeOff.overlap"));
    }

    @Test
    void reportsTheDaysAlreadyTaken() {
        TimeOffPolicy policy = policy(teamEmployee(), MONDAY, MONDAY,
                List.of(new LeaveRequest(1, 1, 4, MONDAY, MONDAY, LeaveRequestStatus.PENDING, LeaveRequestType.VACATION)),
                Map.of(7L, schedule(EIGHT, SIXTEEN)), Map.of());

        assertEquals(List.of("timeOff.overlap"), codes(policy.validate()));
    }

    @ParameterizedTest
    @EnumSource(LeaveRequestType.class)
    void rejectsTheDaysThatDoNotFitInTheAllowance(LeaveRequestType type) {
        LocalDate lastTaken = MONDAY.datesUntil(MONDAY.plusDays(60))
                .filter(day -> day.getDayOfWeek().getValue() <= 5)
                .skip(type.daysPerYear() - 2).findFirst().orElseThrow();
        LocalDate next = lastTaken.plusDays(1);
        List<LeaveRequest> taken = List.of(
                new LeaveRequest(1, 1, 4, MONDAY, lastTaken, LeaveRequestStatus.PENDING, type));
        TimeOffPolicy exactlyTheAllowance = new TimeOffPolicy(teamEmployee(), schedule(EIGHT, SIXTEEN),
                taken, next, next, type, Map.of(7L, schedule(EIGHT, SIXTEEN)), Map.of());
        TimeOffPolicy exceeded = new TimeOffPolicy(teamEmployee(), schedule(EIGHT, SIXTEEN),
                taken, next, next.plusDays(3), type, Map.of(7L, schedule(EIGHT, SIXTEEN)), Map.of());

        assertTrue(exactlyTheAllowance.validate().isValid());
        assertEquals(List.of("timeOff.allowance.exceeded"), codes(exceeded.validate()));
    }

    @Test
    void requiresATeam() {
        TimeOffPolicy policy = policy(employee(null), MONDAY, MONDAY, List.of(), Map.of(), Map.of());

        assertEquals(List.of("timeOff.team.required"), codes(policy.validate()));
    }

    @Test
    void requiresATeammateToCoverTheAbsence() {
        TimeOffPolicy covered = policy(teamEmployee(), MONDAY, MONDAY, List.of(),
                Map.of(7L, schedule(EIGHT, SIXTEEN)), Map.of());
        TimeOffPolicy absent = policy(teamEmployee(), MONDAY, MONDAY, List.of(),
                Map.of(7L, schedule(EIGHT, SIXTEEN)), Map.of(7L, Set.of(MONDAY)));
        TimeOffPolicy alone = policy(teamEmployee(), MONDAY, MONDAY, List.of(), Map.of(), Map.of());

        assertTrue(covered.validate().isValid());
        assertEquals(List.of("timeOff.coverage.uncovered"), codes(absent.validate()));
        assertEquals(List.of("timeOff.coverage.uncovered"), codes(alone.validate()));
    }

    @Test
    void acceptsTeammatesThatCoverTheShiftTogether() {
        Map<Long, Schedule> teammates = Map.of(
                7L, schedule(EIGHT, LocalTime.of(12, 0)),
                8L, schedule(LocalTime.of(12, 0), SIXTEEN));

        assertTrue(policy(teamEmployee(), MONDAY, MONDAY, List.of(), teammates, Map.of()).validate().isValid());
    }

    @Test
    void rejectsEvenSmallGapsBetweenAvailableShifts() {
        Map<Long, Schedule> teammates = Map.of(
                7L, schedule(EIGHT, LocalTime.of(12, 0)),
                8L, schedule(LocalTime.of(12, 1), SIXTEEN));
        assertEquals(List.of("timeOff.coverage.uncovered"),
                codes(policy(teamEmployee(), MONDAY, MONDAY, List.of(), teammates, Map.of()).validate()));
    }

    private static TimeOffPolicy policy(Employee employee, LocalDate start, LocalDate end) {
        return policy(employee, start, end, List.of(), Map.of(7L, schedule(EIGHT, SIXTEEN)), Map.of());
    }

    private static TimeOffPolicy policy(Employee employee, LocalDate start, LocalDate end,
            List<LeaveRequest> requests, Map<Long, Schedule> teammates,
            Map<Long, Set<LocalDate>> absences) {
        return new TimeOffPolicy(employee, schedule(EIGHT, SIXTEEN), requests, start, end, LeaveRequestType.VACATION, teammates,
                absences);
    }

    private static Employee employee(Long workTeamId) {
        Employee employee = new Employee();
        employee.setNif("12345678Z");
        employee.setName("Ada");
        employee.setSurname("Lovelace");
        employee.setEmail("ada@example.com");
        employee.setAddressLine1("Street 1");
        employee.setWorkTeamId(workTeamId);
        employee.setActive(true);
        return employee;
    }

    private static Employee teamEmployee() {
        return employee(1L);
    }

    private static List<String> codes(ValidationResult result) {
        return result.errors().stream().map(ValidationError::code).toList();
    }

    private static Schedule schedule(LocalTime start, LocalTime end) {
        Schedule schedule = new Schedule();
        schedule.setWorkdayType(WorkdayType.FULL_TIME);
        schedule.setPeriods(new ArrayList<>(List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY, DayOfWeek.FRIDAY).stream()
                .map(day -> new WorkPeriod(0, 0, 0, day, start, end))
                .collect(Collectors.toList())));
        return schedule;
    }
}
