package ips103.app.persistence.sql.impl;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;
import ips103.app.domain.entity.PassPurchase;
import ips103.app.persistence.PassPurchases;
import ips103.app.persistence.sql.impl.gateway.PassPurchaseGateway;

/** SQL purchase repository bound to the unit of work's transaction. */
public final class SqlPassPurchases implements PassPurchases {
    private final Connection connection;
    private final PassPurchaseGateway gateway = new PassPurchaseGateway();
    public SqlPassPurchases(Connection connection) { this.connection = connection; }
    @Override
    public PassPurchase save(PassPurchase purchase) {
        gateway.insert(connection, purchase);
        return purchase;
    }
    @Override
    public Optional<PassPurchase> findById(long id) { return gateway.findById(connection, id); }
    @Override
    public List<PassPurchase> findOfMember(long memberId) { return gateway.findOfMember(connection, memberId); }
    @Override
    public Optional<PassPurchase> findByRequestToken(long memberId, String token) {
        return gateway.findByRequestToken(connection, memberId, token);
    }
}
