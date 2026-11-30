package ips103.app.persistence.sql.impl;

import java.sql.Connection;
import java.util.List;

import ips103.app.domain.entity.Receipt;
import ips103.app.domain.value.Period;
import ips103.app.persistence.Receipts;
import ips103.app.persistence.sql.impl.gateway.ReceiptGateway;

/**
 * Implementation of the {@link Receipts} contract over the database.
 */
public final class SqlReceipts implements Receipts {
    private final Connection connection;
    private final ReceiptGateway receipts = new ReceiptGateway();

    /**
     * Creates the repository bound to an open connection.
     *
     * @param connection open connection of the transaction in progress.
     */
    public SqlReceipts(Connection connection) {
        assert connection != null : "connection cannot be null";
        this.connection = connection;
    }

    /** {@inheritDoc} */
    @Override
    public Receipt save(Receipt receipt) {
        receipts.insert(connection, receipt);
        return receipt;
    }

    /** {@inheritDoc} */
    @Override
    public List<Receipt> findWithin(Period span) {
        return receipts.findWithin(connection, span);
    }

    /** {@inheritDoc} */
    @Override
    public boolean exists(long memberId, Period period) {
        return receipts.exists(connection, memberId, period);
    }

    /** {@inheritDoc} */
    @Override
    public List<Receipt> findOfMember(long memberId) {
        return receipts.findOfMember(connection, memberId);
    }
}