package ips103.app.domain.value;

/**
 * Right a person exercises over their personal data.
 */
public enum PersonalDataRight {
    /** To see everything the club holds about them. */
    ACCESS,
    /** To take their data away in a form another program can read. */
    EXPORT,
    /** To correct what is wrong. */
    RECTIFY,
    /** To object to a use of their data: being found by other members (art. 21 GDPR). */
    OBJECT,
    /** To have their data erased. */
    ERASE,
    /** To have their NIF changed, once the administrator checks it. */
    CHANGE_NIF
}
