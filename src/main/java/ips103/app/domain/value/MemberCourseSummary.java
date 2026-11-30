package ips103.app.domain.value;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Set;

/**
 * Immutable member-facing course snapshot. Names are display data; IDs identify
 * the stored course, facility and coach. Fees are monthly EUR cents and duration
 * remains the existing whole-hour value. Free places count active enrollments
 * only. A position is present exactly when participation is WAITING, starting at 1.
 * Member activity is included so the view can disable new signup/queue actions;
 * it never prevents an already enrolled member from quitting.
 */
public record MemberCourseSummary(long courseId, String name, long facilityId, String facilityName,
        long coachId, String coachName, LocalDate startDate, LocalDate endDate,
        Set<DayOfWeek> days, LocalTime sessionStart, int sessionHours, long monthlyFeeCents,
        int capacity, int freePlaces, boolean memberActive, CourseParticipation participation,
        OptionalInt waitingPosition) {

    public MemberCourseSummary {
        days = Set.copyOf(days);
        Objects.requireNonNull(participation, "participation");
        Objects.requireNonNull(waitingPosition, "waitingPosition");
        if (capacity <= 0 || freePlaces < 0 || freePlaces > capacity)
            throw new IllegalArgumentException("Free places must be between zero and course capacity");
        if ((participation == CourseParticipation.WAITING) != waitingPosition.isPresent()
                || (waitingPosition.isPresent() && waitingPosition.getAsInt() < 1))
            throw new IllegalArgumentException("Only waiting members have a positive queue position");
    }
}
