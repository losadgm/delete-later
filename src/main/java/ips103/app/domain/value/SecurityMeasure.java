package ips103.app.domain.value;

/**
 * Technical or organisational measure that protects the personal data the club keeps,
 * as its record of processing activities describes them (art. 30.1.g GDPR).
 */
public enum SecurityMeasure {
    /** Each account reaches only what its role needs, and one's own data only oneself. */
    ACCESS_BY_ROLE,
    /** Members see each other by a username and a short name, never by email nor NIF. */
    MINIMISATION,
    /** A change made over an old copy of a record is refused. */
    VERSIONED_CHANGES,
    /** Erasing blanks the personal data and closes what the person still had pending. */
    ERASURE,
    /** Every right exercised is recorded, without what it asked for once resolved. */
    REQUEST_LOG,
    /** The data stay in the database of the club; only the direct debit file leaves it. */
    STORAGE
}
