package ips103.app.domain.value;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Course a member is or was enrolled in, with the days they joined and left.
 *
 * @param course          name of the course.
 * @param enrolledOn      day the member enrolled.
 * @param cancelledOn     day the member left the course, if they did.
 * @param startDate       first day of the course.
 * @param endDate         last day of the course.
 * @param monthlyFeeCents fee of each month, in cents.
 */
public record MemberCourse(String course, LocalDate enrolledOn, Optional<LocalDate> cancelledOn, LocalDate startDate,
        LocalDate endDate, long monthlyFeeCents) {
}
