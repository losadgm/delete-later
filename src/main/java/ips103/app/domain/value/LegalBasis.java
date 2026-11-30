package ips103.app.domain.value;

/**
 * Ground on which the club may process personal data (art. 6.1 GDPR).
 */
public enum LegalBasis {
    /** Needed to perform the membership or the employment contract (art. 6.1.b). */
    CONTRACT,
    /** Needed to meet a legal obligation of the club, such as keeping its receipts (art. 6.1.c). */
    LEGAL_OBLIGATION,
    /** A legitimate interest of the club that does not override the rights of the person (art. 6.1.f). */
    LEGITIMATE_INTEREST
}
