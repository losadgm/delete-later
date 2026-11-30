package ips103.app.service.receipt.impl.command;

import java.time.YearMonth;
import java.util.List;

import ips103.app.domain.entity.Receipt;
import ips103.app.domain.value.Period;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that lists the receipts of the months from the first to the last.
 */
@RequiresPermission(Permission.MANAGE_RECEIPTS)
public final class ListReceipts implements Command<List<Receipt>> {
    private final YearMonth from;
    private final YearMonth to;

    /**
     * Creates the command.
     *
     * @param from first month.
     * @param to   last month.
     */
    public ListReceipts(YearMonth from, YearMonth to) {
        assert from != null && to != null : "the months cannot be null";
        this.from = from;
        this.to = to;
    }

    /**
     * Lists the receipts of the months.
     *
     * @param work operations available during the command.
     * @return the receipts, by month and then by number.
     * @throws BusinessException if the last month is before the first.
     */
    @Override
    public List<Receipt> execute(UnitOfWork work) throws BusinessException {
        BusinessChecks.check(!to.isBefore(from), "to", "receipt.months.order");
        return work.forReceipts().findWithin(new Period(from.atDay(1), to.atEndOfMonth()));
    }
}