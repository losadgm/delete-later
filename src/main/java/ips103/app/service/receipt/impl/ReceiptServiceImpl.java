package ips103.app.service.receipt.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import ips103.app.domain.entity.Receipt;
import ips103.app.service.CommandExecutor;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.receipt.ChargeSource;
import ips103.app.service.receipt.ReceiptService;
import ips103.app.service.receipt.impl.command.GenerateReceiptsForMonths;
import ips103.app.service.receipt.impl.command.ListReceipts;

/** Implementation of the receipt use cases over the command executor. */
public final class ReceiptServiceImpl implements ReceiptService {
    private final CommandExecutor commands;
    private final Clock clock;
    private final ChargeSource charges;
    private final String creditor;

    /**
     * Creates the service.
     *
     * @param commands executor that runs the commands.
     * @param clock    clock that tells today.
     * @param charges  where the charges of a month come from.
     * @param creditor name of the club, which collects the receipts from the bank.
     */
    public ReceiptServiceImpl(CommandExecutor commands, Clock clock, ChargeSource charges, String creditor) {
        assert commands != null : "the executor cannot be null";
        assert clock != null : "the clock cannot be null";
        assert charges != null : "the charge source cannot be null";
        assert creditor != null && !creditor.isBlank() : "the creditor cannot be blank";
        this.commands = commands;
        this.clock = clock;
        this.charges = charges;
        this.creditor = creditor;
    }

    /** {@inheritDoc} */
    @Override
    public YearMonth currentMonth() {
        return YearMonth.now(clock);
    }

    /** {@inheritDoc} */
    @Override
    public List<Receipt> generate(YearMonth from, YearMonth to) throws BusinessException {
        assert from != null && to != null : "the months cannot be null";
        return commands.execute(new GenerateReceiptsForMonths(from, to, LocalDate.now(clock), charges));
    }

    /** {@inheritDoc} */
    @Override
    public List<Receipt> list(YearMonth from, YearMonth to) throws BusinessException {
        assert from != null && to != null : "the months cannot be null";
        return commands.execute(new ListReceipts(from, to));
    }

    /** {@inheritDoc} */
    @Override
    public String exportForBank(List<Receipt> receipts) {
        assert receipts != null : "the receipts cannot be null";
        return SepaDirectDebit.write(receipts, creditor, LocalDateTime.now(clock));
    }
}