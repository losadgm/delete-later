package ips103.app.domain.validation.personaldata;

/**
 * What the rules of carrying out an erasure look at.
 *
 * @param pending        whether the request still waits for the administrator.
 * @param activeEmployee whether the person still works at the club.
 */
public record ErasureFacts(boolean pending, boolean activeEmployee) {
}
