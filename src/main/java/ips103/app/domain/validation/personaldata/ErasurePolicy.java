package ips103.app.domain.validation.personaldata;

import ips103.app.domain.validation.rule.Rule;

/**
 * Rules of asking for an erasure of personal data and of carrying it out.
 */
public final class ErasurePolicy {
    /** Data already erased cannot be erased again. */
    public static final Rule<ErasureRequestFacts> NOT_ERASED = Rule.breaks("person",
            "personaldata.erase.erased", ErasureRequestFacts::erased);

    /** A request cannot be withdrawn, so there is no point in a second one. */
    public static final Rule<ErasureRequestFacts> NOT_REQUESTED_YET = Rule.breaks("request",
            "personaldata.erase.alreadyRequested", ErasureRequestFacts::alreadyRequested);

    /** The request is confirmed by typing the username, so nothing is asked by a slip. */
    public static final Rule<ErasureRequestFacts> CONFIRMED = Rule.breaks("confirmation",
            "personaldata.erase.confirmation", facts -> !facts.typed().trim().equals(facts.expected()));

    /** Every rule of asking for an erasure. */
    public static final Rule<ErasureRequestFacts> TO_REQUEST = Rule.all(NOT_ERASED, NOT_REQUESTED_YET, CONFIRMED);

    /** A request is carried out once. */
    public static final Rule<ErasureFacts> STILL_PENDING = Rule.breaks("request",
            "personaldata.request.resolved", facts -> !facts.pending());

    /** Someone who still works at the club keeps their data until the club lets them go. */
    public static final Rule<ErasureFacts> NOT_AN_ACTIVE_EMPLOYEE = Rule.breaks("employment",
            "personaldata.erase.activeEmployee", ErasureFacts::activeEmployee);

    /** Every rule of carrying out an erasure. */
    public static final Rule<ErasureFacts> TO_CARRY_OUT = Rule.firstOf(STILL_PENDING, NOT_AN_ACTIVE_EMPLOYEE);

    private ErasurePolicy() {
    }
}
