package ips103.app.domain.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import ips103.app.domain.value.PersonalDataRequestStatus;
import ips103.app.domain.value.PersonalDataRight;

/**
 * Entity in the domain that records a right exercised over the personal data of a
 * person, without any of that data once it is resolved.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PersonalDataRequest {
    /** Time the club has to answer a request once it is received (art. 12.3 GDPR). */
    public static final Period ANSWER_WITHIN = Period.ofMonths(1);

    private long id;
    private int version;
    /** Person whose data the right was exercised over. */
    private long personId;
    private PersonalDataRight kind = PersonalDataRight.ACCESS;
    /** Person who acted: the person themselves, or an administrator on their behalf. */
    private long actedBy;
    private LocalDateTime requestedAt;
    /** Where it stands: a right exercised at once is done as it is recorded. */
    private PersonalDataRequestStatus status = PersonalDataRequestStatus.DONE;
    /** What a pending request asks for, as the new NIF of a change; empty otherwise. */
    private String detail = "";
    /** Person who resolved it; {@code null} while it is pending. */
    private Long resolvedBy;
    /** When it was resolved; {@code null} while it is pending. */
    private LocalDateTime resolvedAt;

    /**
     * A right exercised at once, done as it is recorded.
     *
     * @param personId person whose data it is.
     * @param kind     right exercised.
     * @param actedBy  person who exercised it.
     * @param at       when.
     * @return the request, not saved yet.
     */
    public static PersonalDataRequest done(long personId, PersonalDataRight kind, long actedBy, LocalDateTime at) {
        assert kind != null && at != null : "the kind and the time cannot be null";
        return new PersonalDataRequest(0, 0, personId, kind, actedBy, at, PersonalDataRequestStatus.DONE, "",
                actedBy, at);
    }

    /**
     * A right the administrator has to carry out.
     *
     * @param personId person whose data it is.
     * @param kind     right asked for.
     * @param actedBy  person who asked for it.
     * @param at       when.
     * @param detail   what it asks for, empty when the kind says it all.
     * @return the request, not saved yet.
     */
    public static PersonalDataRequest pending(long personId, PersonalDataRight kind, long actedBy, LocalDateTime at,
            String detail) {
        assert kind != null && at != null && detail != null : "the kind, the time and the detail cannot be null";
        return new PersonalDataRequest(0, 0, personId, kind, actedBy, at, PersonalDataRequestStatus.PENDING, detail,
                null, null);
    }

    /**
     * @return the last day the club has to answer the request.
     */
    public LocalDate answerBy() {
        return requestedAt.toLocalDate().plus(ANSWER_WITHIN);
    }

    /**
     * @return whether it still waits for the administrator.
     */
    public boolean isPending() {
        return status == PersonalDataRequestStatus.PENDING;
    }

    /**
     * Resolves the request; what it asked for is no longer kept.
     *
     * @param outcome DONE or REJECTED.
     * @param by      person who resolved it.
     * @param at      when.
     */
    public void resolve(PersonalDataRequestStatus outcome, long by, LocalDateTime at) {
        assert outcome != null && outcome != PersonalDataRequestStatus.PENDING : "a request resolves done or rejected";
        assert at != null : "the time cannot be null";
        status = outcome;
        resolvedBy = by;
        resolvedAt = at;
        detail = "";
    }
}
