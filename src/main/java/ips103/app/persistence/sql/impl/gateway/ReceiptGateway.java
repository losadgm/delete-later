package ips103.app.persistence.sql.impl.gateway;

import java.sql.Connection;
import java.util.List;

import lombok.SneakyThrows;
import org.apache.commons.dbutils.BasicRowProcessor;
import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.RowProcessor;
import org.apache.commons.dbutils.handlers.BeanListHandler;
import org.apache.commons.dbutils.handlers.ScalarHandler;

import ips103.app.domain.entity.Receipt;
import ips103.app.domain.value.Period;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.IsoDateTimeProcessor;
import ips103.app.persistence.sql.impl.utils.SqlQueries;

/**
 * Table Data Gateway of the {@code Receipts} table.
 */
public class ReceiptGateway {
    /** Initial version assigned by the database on insert. */
    private static final int INITIAL_VERSION = 1;

    /** Maps rows with the date columns parsed, which the default processor cannot. */
    private static final RowProcessor ROW_PROCESSOR = new BasicRowProcessor(new IsoDateTimeProcessor());

    private static final String SQL_INSERT = SqlQueries.get("receipt.insert");
    private static final String SQL_FIND_WITHIN = SqlQueries.get("receipt.findWithin");
    private static final String SQL_COUNT = SqlQueries.get("receipt.count");
    private static final String SQL_FIND_OF_MEMBER = SqlQueries.get("receipt.findOfMember");

    private final QueryRunner runner = new QueryRunner();

    /**
     * Inserts a receipt and assigns it the generated id and version.
     *
     * @param connection open transaction connection.
     * @param receipt    receipt to insert; the generated id and version are
     *                   assigned to it.
     * @return the generated id.
     * @throws PersistenceException if the insert fails or the database does not
     *                              generate an id.
     */
    @SneakyThrows
    public long insert(Connection connection, Receipt receipt) {
        assert receipt != null : "receipt cannot be null";
        assert receipt.getMemberId() > 0 : "the member must be saved first: " + receipt.getMemberId();
        assert receipt.getIssueDate() != null : "issueDate cannot be null";
        assert receipt.getPeriodStart() != null && receipt.getPeriodEnd() != null : "the period cannot be null";
        assert !receipt.getMemberName().isBlank() && !receipt.getMemberNif().isBlank() : "the payer is needed";

        Number id = runner.insert(connection, SQL_INSERT, new ScalarHandler<Number>(), receipt.getMemberId(),
                receipt.getMemberName(), receipt.getMemberNif(), receipt.getCourseFee(), receipt.getAmountCents(), receipt.getIssueDate().toString(),
                receipt.getPeriodStart().toString(), receipt.getPeriodEnd().toString(), receipt.getDescription());
        if (id == null)
            throw new PersistenceException("The database did not generate an id for the receipt");
        receipt.setId(id.longValue());
        receipt.setVersion(INITIAL_VERSION);
        return id.longValue();
    }

    /**
     * Finds the receipts whose period falls inside a span of days, with the payer
     * each one was issued to.
     *
     * @param connection open transaction connection.
     * @param span       span of days the receipts must be inside of.
     * @return the receipts, by period and then by number, empty if there are none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<Receipt> findWithin(Connection connection, Period span) {
        assert span != null : "span cannot be null";
        return runner.query(connection, SQL_FIND_WITHIN, new BeanListHandler<>(Receipt.class, ROW_PROCESSOR),
                span.start().toString(), span.end().toString());
    }

    /**
     * Finds every receipt of a member.
     *
     * @param connection open transaction connection.
     * @param memberId   member the receipts were issued to.
     * @return the receipts, the latest period first, empty if there are none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<Receipt> findOfMember(Connection connection, long memberId) {
        assert memberId > 0 : "member id must be positive: " + memberId;
        return runner.query(connection, SQL_FIND_OF_MEMBER, new BeanListHandler<>(Receipt.class, ROW_PROCESSOR),
                memberId);
    }

    /**
     * Tells whether a member has a receipt in a period.
     *
     * @param connection open transaction connection.
     * @param memberId   member of the receipt.
     * @param period     period of the receipt.
     * @return {@code true} if the member has a receipt in the period.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public boolean exists(Connection connection, long memberId, Period period) {
        assert memberId > 0 : "member id must be positive: " + memberId;
        assert period != null : "period cannot be null";

        return runner.query(connection, SQL_COUNT, new ScalarHandler<Number>(), memberId,
                period.start().toString(), period.end().toString()).longValue() > 0;
    }
}