package ips103.app.service.receipt.impl;

import java.util.List;

import ips103.app.domain.value.Charge;
import ips103.app.domain.value.Period;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.receipt.ChargeSource;

/**
 * Provisional source: it charges nothing. The application has no courses or
 * enrollments yet, so there is nothing to charge until a real source replaces it.
 */
public final class NoChargeSource implements ChargeSource {

    /** {@inheritDoc} */
    @Override
    public List<Charge> chargesFor(UnitOfWork work, Period period) {
        return List.of();
    }
}