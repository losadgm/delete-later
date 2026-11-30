package ips103.app.domain.value;

/**
 * What a member has to pay for one course.
 *
 * @param course      name of the course.
 * @param amountCents amount to pay for the course, in cents.
 */
public record CourseCharge(String course, long amountCents) {
}