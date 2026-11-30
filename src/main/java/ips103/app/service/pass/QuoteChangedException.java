package ips103.app.service.pass;

import ips103.app.domain.validation.ValidationResult;
import ips103.app.domain.value.PassQuote;
import ips103.app.service.exceptions.BusinessException;

/** A changed price needs another explicit submission after reviewing this quote. */
public final class QuoteChangedException extends BusinessException {
    private static final long serialVersionUID = 1L;
    private final PassQuote currentQuote;

    public QuoteChangedException(PassQuote currentQuote) {
        super(ValidationResult.valid().add("quote", "pass.quote.changed"));
        this.currentQuote = currentQuote;
    }

    public PassQuote currentQuote() { return currentQuote; }
}
