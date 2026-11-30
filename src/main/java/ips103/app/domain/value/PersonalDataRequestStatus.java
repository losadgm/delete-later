package ips103.app.domain.value;

/**
 * Where a request over personal data stands.
 */
public enum PersonalDataRequestStatus {
    /** Waiting for the administrator. */
    PENDING,
    /** Carried out. */
    DONE,
    /** Turned down by the administrator. */
    REJECTED
}
