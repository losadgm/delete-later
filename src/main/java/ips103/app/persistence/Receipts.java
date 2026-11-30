package ips103.app.persistence;

import java.util.List;

import ips103.app.domain.entity.Receipt;
import ips103.app.domain.value.Period;

/**
 * Access to the receipts of the members.
 */
public interface Receipts {

    /**
     * Saves a new receipt.
     *
     * @param receipt receipt to save; the assigned id and version are set on it.
     * @return the saved receipt.
     */
    Receipt save(Receipt receipt);

    /**
     * Returns the receipts whose period falls inside a span of days.
     *
     * @param span span of days the receipts must be inside of.
     * @return the receipts, by period and then by number, empty if there are none.
     */
    List<Receipt> findWithin(Period span);

    /**
     * Tells whether a member already has a receipt in a period. A member gets one
     * receipt per period, which covers all of their courses.
     *
     * @param memberId member of the receipt.
     * @param period   period of the receipt.
     * @return {@code true} if the member has a receipt in the period.
     */
    boolean exists(long memberId, Period period);

    /**
     * Finds every receipt of a member.
     *
     * @param memberId member the receipts were issued to.
     * @return the receipts, the latest period first, empty if there are none.
     */
    List<Receipt> findOfMember(long memberId);
}