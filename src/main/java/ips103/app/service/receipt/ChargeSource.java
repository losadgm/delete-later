package ips103.app.service.receipt;

import java.util.List;

import ips103.app.domain.value.Charge;
import ips103.app.domain.value.Period;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.exceptions.BusinessException;

/**
 * Where the charges of a period come from: what each member has to pay for the
 * courses they are enrolled in.
 */
@FunctionalInterface
public interface ChargeSource {

    /**
     * Returns what has to be charged in a period.
     *
     * @param work   operations available during the command.
     * @param period period to charge.
     * @return the charges, one per member, empty if there is nothing to charge.
     * @throws BusinessException if the charges cannot be worked out.
     */
    List<Charge> chargesFor(UnitOfWork work, Period period) throws BusinessException;
}