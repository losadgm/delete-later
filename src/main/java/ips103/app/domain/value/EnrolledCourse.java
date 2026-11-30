package ips103.app.domain.value;

/**
 * A course a member is enrolled in and has to pay in a period.
 *
 * @param memberId    member enrolled.
 * @param course      name of the course.
 * @param amountCents what the member pays for the course in the period, in cents.
 */
public record EnrolledCourse(long memberId, String course, long amountCents) {
}