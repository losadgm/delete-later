package ips103.app.service.receipt.impl;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ips103.app.domain.value.Charge;
import ips103.app.domain.value.CourseCharge;
import ips103.app.domain.value.EnrolledCourse;
import ips103.app.domain.value.Period;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.receipt.ChargeSource;

/**
 * Source of the charges of a period: every member pays, in one receipt, the
 * courses whose dates and enrollment episodes overlap the period. Cancellation
 * dates are inclusive; re-enrollment episodes are deduplicated by the repository
 * to one full fee per member/course/month. Waiting entries are never charged.
 */
public final class EnrollmentChargeSource implements ChargeSource {

    /** {@inheritDoc} */
    @Override
    public List<Charge> chargesFor(UnitOfWork work, Period period) {
        assert work != null : "the unit of work cannot be null";
        assert period != null : "the period cannot be null";

        Map<Long, List<CourseCharge>> coursesByMember = new LinkedHashMap<>();
        for (EnrolledCourse enrolled : work.forEnrollments().findToPay(period))
            coursesByMember.computeIfAbsent(enrolled.memberId(), id -> new ArrayList<>())
                    .add(new CourseCharge(enrolled.course(), enrolled.amountCents()));
        String description = "Course fees " + YearMonth.from(period.start());
        return coursesByMember.entrySet().stream()
                .map(entry -> new Charge(entry.getKey(), entry.getValue(), description)).toList();
    }
}
