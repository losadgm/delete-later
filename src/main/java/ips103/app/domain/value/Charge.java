package ips103.app.domain.value;

import java.util.List;

/**
 * What a member has to pay in a period: the data a receipt is generated from.
 * It covers one or more courses of the member.
 *
 * @param memberId    member who has to pay.
 * @param courses     courses that are charged, each with its amount.
 * @param description what the receipt is for.
 */
public record Charge(long memberId, List<CourseCharge> courses, String description) {

    /** Creates the charge with its own copy of the courses. */
    public Charge {
        courses = List.copyOf(courses);
    }

    /** @return the amount of all the courses together, in cents. */
    public long totalCents() {
        return courses.stream().mapToLong(CourseCharge::amountCents).sum();
    }

    /** @return the names of the courses, separated by commas. */
    public String courseNames() {
        return String.join(", ", courses.stream().map(CourseCharge::course).toList());
    }
}