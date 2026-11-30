package ips103.app.service.receipt;

import java.time.YearMonth;
import java.util.List;

import ips103.app.domain.entity.Receipt;
import ips103.app.service.exceptions.BusinessException;

/** Administrator use cases for the receipts of some months. */
public interface ReceiptService {

    /**
     * Returns the month today belongs to.
     *
     * @return the current month.
     */
    YearMonth currentMonth();

    /**
     * Generates the receipts of every month from the first to the last, both
     * included. A member who already has the receipt of a month does not get it
     * twice.
     *
     * @param from first month.
     * @param to   last month.
     * @return the receipts that were generated now, empty if there was nothing
     *         new to charge.
     * @throws BusinessException if the last month is before the first or a charge
     *                           is not valid; then no receipt is generated.
     */
    List<Receipt> generate(YearMonth from, YearMonth to) throws BusinessException;

    /**
     * Lists the receipts of the months from the first to the last, both included.
     *
     * @param from first month.
     * @param to   last month.
     * @return the receipts, by month and then by number.
     * @throws BusinessException if the last month is before the first.
     */
    List<Receipt> list(YearMonth from, YearMonth to) throws BusinessException;

    /**
     * Writes some receipts in the format the banks take (SEPA direct debit).
     *
     * @param receipts receipts to export.
     * @return the content of the file for the bank.
     */
    String exportForBank(List<Receipt> receipts);
}