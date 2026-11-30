package ips103.app.domain.validation.personaldata;

import ips103.app.domain.validation.EmailPolicy;
import ips103.app.domain.validation.NifPolicy;
import ips103.app.domain.validation.rule.Rule;

/**
 * Rules of correcting one's personal data, and of the change of NIF the
 * administrator applies.
 */
public final class CorrectionPolicy {
    /** Everyone is known by a name. */
    public static final Rule<CorrectionFacts> NAME_GIVEN = Rule.breaks("name", "personaldata.name.required",
            facts -> facts.name().isBlank());

    /** And by a surname. */
    public static final Rule<CorrectionFacts> SURNAME_GIVEN = Rule.breaks("surname",
            "personaldata.surname.required", facts -> facts.surname().isBlank());

    /** The club writes to the email, so it must be an address. */
    public static final Rule<CorrectionFacts> EMAIL_VALID = Rule.breaks("email", "personaldata.email.invalid",
            facts -> !EmailPolicy.validate(facts.email()).isValid());

    /** The staff is found by their email, so two people cannot share it. */
    public static final Rule<CorrectionFacts> EMAIL_FREE = Rule.breaks("email", "personaldata.email.taken",
            CorrectionFacts::emailTaken);

    /** The club needs where to send what it must send. */
    public static final Rule<CorrectionFacts> ADDRESS_GIVEN = Rule.breaks("addressLine1",
            "personaldata.addressLine1.required", facts -> facts.addressLine1().isBlank());

    /** A new NIF must be an identity document. */
    public static final Rule<CorrectionFacts> NEW_NIF_VALID = Rule.breaks("nif", "personaldata.nif.invalid",
            facts -> facts.changesTheNif() && !NifPolicy.validate(facts.nif()).isValid());

    /** Nobody else may hold it. */
    public static final Rule<CorrectionFacts> NEW_NIF_FREE = Rule.breaks("nif", "personaldata.nif.taken",
            facts -> facts.changesTheNif() && facts.nifTaken());

    /** One change of NIF waits at a time. */
    public static final Rule<CorrectionFacts> NO_NIF_CHANGE_WAITING = Rule.breaks("nif",
            "personaldata.nif.alreadyRequested", facts -> facts.changesTheNif() && facts.nifChangeRequested());

    /** Every rule of a correction. */
    public static final Rule<CorrectionFacts> TO_CORRECT = Rule.all(NAME_GIVEN, SURNAME_GIVEN,
            Rule.firstOf(EMAIL_VALID, EMAIL_FREE), ADDRESS_GIVEN,
            Rule.firstOf(NEW_NIF_VALID, NEW_NIF_FREE, NO_NIF_CHANGE_WAITING));

    /** A request is applied once. */
    public static final Rule<NifChangeFacts> STILL_PENDING = Rule.breaks("request",
            "personaldata.request.resolved", facts -> !facts.pending());

    /** An erased person keeps no NIF: giving them one would identify them again. */
    public static final Rule<NifChangeFacts> NOT_ERASED = Rule.breaks("request", "personaldata.erase.erased",
            NifChangeFacts::erased);

    /** The NIF was checked when asked for; nobody may have taken it since. */
    public static final Rule<NifChangeFacts> STILL_FREE = Rule.breaks("nif", "personaldata.nif.taken",
            NifChangeFacts::taken);

    /** Every rule of applying a change of NIF. */
    public static final Rule<NifChangeFacts> TO_APPLY = Rule.firstOf(STILL_PENDING, NOT_ERASED, STILL_FREE);

    private CorrectionPolicy() {
    }
}
