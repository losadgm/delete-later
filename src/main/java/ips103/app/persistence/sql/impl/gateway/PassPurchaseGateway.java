package ips103.app.persistence.sql.impl.gateway;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.ResultSetHandler;
import org.apache.commons.dbutils.handlers.ScalarHandler;
import ips103.app.domain.entity.PassPurchase;
import ips103.app.domain.value.PassPaymentMethod;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.SqlQueries;
import lombok.SneakyThrows;

/** Table data gateway for immutable historical purchase headers. */
public final class PassPurchaseGateway {
    private final QueryRunner runner = new QueryRunner();
    @SneakyThrows
    public void insert(Connection connection, PassPurchase purchase) {
        Number id = runner.insert(connection, SqlQueries.get("passPurchase.insert"), new ScalarHandler<Number>(),
                purchase.getMemberId(), purchase.getPurchasedAt().toString(), purchase.getSubtotalCents(),
                purchase.getVolumePercent(), purchase.getMemberPercent(), purchase.getFamilyPercent(),
                purchase.getTotalCents(), purchase.getPaymentMethod().name(), purchase.getRequestToken());
        if (id == null) throw new PersistenceException("No generated ID for pass purchase");
        purchase.setId(id.longValue());
    }
    @SneakyThrows
    public Optional<PassPurchase> findById(Connection connection, long id) {
        return runner.query(connection, SqlQueries.get("passPurchase.findById"), row(), id);
    }
    @SneakyThrows
    public Optional<PassPurchase> findByRequestToken(Connection connection, long memberId, String token) {
        return runner.query(connection, SqlQueries.get("passPurchase.findByRequestToken"), row(), memberId, token);
    }
    /** Finds the purchases of a member, the latest first. */
    @SneakyThrows
    public List<PassPurchase> findOfMember(Connection connection, long memberId) {
        return runner.query(connection, SqlQueries.get("passPurchase.findOfMember"), rows -> {
            List<PassPurchase> purchases = new ArrayList<>();
            while (rows.next())
                purchases.add(purchase(rows));
            return purchases;
        }, memberId);
    }
    private static ResultSetHandler<Optional<PassPurchase>> row() {
        return rows -> rows.next() ? Optional.of(purchase(rows)) : Optional.empty();
    }
    private static PassPurchase purchase(ResultSet rows) throws SQLException {
        return new PassPurchase(rows.getLong("id"), rows.getLong("memberId"),
                LocalDateTime.parse(rows.getString("purchasedAt")), rows.getInt("subtotalCents"),
                rows.getInt("volumePercent"), rows.getInt("memberPercent"), rows.getInt("familyPercent"),
                rows.getInt("totalCents"), PassPaymentMethod.valueOf(rows.getString("paymentMethod")),
                rows.getString("requestToken"));
    }
}
