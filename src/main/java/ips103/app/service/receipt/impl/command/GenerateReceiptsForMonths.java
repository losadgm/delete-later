package ips103.app.service.receipt.impl.command;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import ips103.app.domain.entity.Receipt;
import ips103.app.domain.value.Period;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.receipt.ChargeSource;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that generates the receipts of every month from the first to the
 * last, both included, in a single transaction.
 */
@RequiresPermission(Permission.MANAGE_RECEIPTS)
public final class GenerateReceiptsForMonths implements Command<List<Receipt>> {
    private final YearMonth from;
    private final YearMonth to;
    private final LocalDate issueDate;
    private final ChargeSource source;

    /**
     * Creates the command.
     *
     * @param from      first month.
     * @param to        last month.
     * @param issueDate day the receipts are issued.
     * @param source    where the charges come from.
     */
    public GenerateReceiptsForMonths(YearMonth from, YearMonth to, LocalDate issueDate, ChargeSource source) {
        assert from != null && to != null : "the months cannot be null";
        assert issueDate != null : "the issue date cannot be null";
        assert source != null : "the charge source cannot be null";
        this.from = from;
        this.to = to;
        this.issueDate = issueDate;
        this.source = source;
    }

    /**
     * Generates, month by month, the receipts that are still missing.
     *
     * @param work operations available during the command.
     * @return the receipts generated now.
     * @throws BusinessException if the last month is before the first or a charge
     *                           is not valid.
     */
    @Override
    public List<Receipt> execute(UnitOfWork work) throws BusinessException {
        BusinessChecks.check(!to.isBefore(from), "to", "receipt.months.order");
        List<Receipt> generated = new ArrayList<>();
        for (YearMonth month = from; !month.isAfter(to); month = month.plusMonths(1))
            generated.addAll(new GenerateReceipts(Period.ofMonth(month), issueDate, source).execute(work));
        return generated;
    }
}