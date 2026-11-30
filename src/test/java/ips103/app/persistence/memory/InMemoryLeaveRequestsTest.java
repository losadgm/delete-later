package ips103.app.persistence.memory;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.domain.value.LeaveRequestType;

class InMemoryLeaveRequestsTest {
    @ParameterizedTest
    @EnumSource(LeaveRequestType.class)
    void preservesCategoryInStoredCopiesAndSnapshots(LeaveRequestType type) {
        var requests = new InMemoryUnitOfWork().forLeaveRequests();
        var date = LocalDate.of(2026, 10, 19);
        var request = requests.save(new LeaveRequest(0, 0, 1, date, date.plusDays(4),
                LeaveRequestStatus.PENDING, type));
        var expected = new LeaveRequest(request.getId(), request.getVersion(), 1, date, date.plusDays(4),
                LeaveRequestStatus.PENDING, type);

        request.setType(type == LeaveRequestType.PERSONAL ? LeaveRequestType.VACATION : LeaveRequestType.PERSONAL);
        assertEquals(List.of(expected), requests.findByEmployee(1));
        assertEquals(List.of(expected), requests.findOverlapping(1, expected));

        var snapshot = requests.snapshot();
        requests.deletePending(1, expected.getId(), expected.getVersion());
        requests.restore(snapshot);
        assertEquals(List.of(expected), requests.findByEmployee(1));
    }
}
