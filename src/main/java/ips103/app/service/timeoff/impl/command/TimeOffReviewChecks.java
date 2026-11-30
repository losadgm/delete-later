package ips103.app.service.timeoff.impl.command;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.time.LocalDate;
import java.util.stream.Collectors;

import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.validation.TimeOffCoveragePolicy;
import ips103.app.domain.validation.ValidationResult;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/** Shared snapshot checks for the warning preview and the transactional decision. */
final class TimeOffReviewChecks {
    private TimeOffReviewChecks() { }

    static LeaveRequest selected(List<LeaveRequest> requests, long id, int version,
            LeaveRequestStatus status) throws BusinessException {
        return BusinessChecks.requirePresent(requests.stream()
                .filter(r -> r.getId() == id && r.getVersion() == version && r.getStatus() == status)
                .findFirst(), "requestId", "timeOff.request.missing");
    }

    static ValidationResult coverage(UnitOfWork work, LeaveRequest request, List<LeaveRequest> approved)
            throws BusinessException {
        var employee = BusinessChecks.requirePresent(work.forEmployees().findById(request.getEmployeeId()),
                "employeeId", "timeOff.employee.missing");
        var schedule = BusinessChecks.requirePresent(work.forSchedules().findById(employee.getScheduleId()),
                "schedule", "timeOff.schedule.missing");
        Map<Long, Schedule> teammates = new LinkedHashMap<>();
        Map<Long, Set<LocalDate>> absences = new LinkedHashMap<>();
        if (employee.getWorkTeamId() != null)
            for (var teammate : work.forEmployees().findActiveByWorkTeam(employee.getWorkTeamId())) {
                if (teammate.getId() == employee.getId())
                    continue;
                teammates.put(teammate.getId(), work.forSchedules().findById(teammate.getScheduleId())
                        .orElse(new Schedule()));
                absences.put(teammate.getId(), approved.stream()
                        .filter(r -> r.getEmployeeId() == teammate.getId())
                        .flatMap(r -> r.getStartDate().datesUntil(r.getEndDate().plusDays(1)))
                        .collect(Collectors.toSet()));
            }
        return new TimeOffCoveragePolicy(employee, schedule, request.getStartDate(), request.getEndDate(),
                teammates, absences).validate();
    }

    static List<LeaveRequest> conflicts(UnitOfWork work, LeaveRequest selected, List<LeaveRequest> requests)
            throws BusinessException {
        var employee = work.forEmployees().findById(selected.getEmployeeId()).orElseThrow();
        var team = work.forEmployees().findActiveByWorkTeam(employee.getWorkTeamId()).stream()
                .map(e -> e.getId()).collect(Collectors.toSet());
        var approved = new java.util.ArrayList<>(requests.stream()
                .filter(r -> r.getStatus() == LeaveRequestStatus.APPROVED).toList());
        if (approved.stream().noneMatch(r -> r.getId() == selected.getId()))
            approved.add(selected);
        var conflicts = new java.util.ArrayList<LeaveRequest>();
        for (var candidate : requests)
            if (candidate.getId() != selected.getId() && candidate.getStatus() == LeaveRequestStatus.PENDING
                    && team.contains(candidate.getEmployeeId())
                    && !candidate.getStartDate().isAfter(selected.getEndDate())
                    && !candidate.getEndDate().isBefore(selected.getStartDate())
                    && !coverage(work, candidate, approved).isValid())
                conflicts.add(candidate);
        return List.copyOf(conflicts);
    }
}
