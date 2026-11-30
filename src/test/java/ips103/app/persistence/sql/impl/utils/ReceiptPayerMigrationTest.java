package ips103.app.persistence.sql.impl.utils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ips103.app.domain.entity.Receipt;
import ips103.app.domain.value.Period;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.gateway.ReceiptGateway;

/** The payer of the receipts is kept on a temporary database made before it was. */
class ReceiptPayerMigrationTest {
    private static final Period NOVEMBER = new Period(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));

    @TempDir
    Path temporary;
    private Database database;

    @BeforeEach
    void legacyDatabase() {
        String url = "jdbc:sqlite:" + temporary.resolve("legacy-receipts.db");
        database = new Database() {
            @Override
            public Connection getConnection() {
                try {
                    return DriverManager.getConnection(url);
                } catch (SQLException error) {
                    throw new PersistenceException("Cannot open temporary migration database", error);
                }
            }
        };
    }

    @Test
    void theReceiptsIssuedBeforeTakeThePayerTheirMemberHasNow() throws SQLException {
        createLegacyReceipts();

        database.upgradeReceiptPayer();

        List<Receipt> receipts = receipts();
        assertEquals(List.of("Grace Hopper", "Alan Turing"), receipts.stream().map(Receipt::getMemberName).toList());
        assertEquals(List.of("12345678Z", "11111111H"), receipts.stream().map(Receipt::getMemberNif).toList());
    }

    @Test
    void anUpgradedDatabaseIsLeftAsItIs() throws SQLException {
        createLegacyReceipts();
        database.upgradeReceiptPayer();

        assertDoesNotThrow(database::upgradeReceiptPayer);
        assertEquals(2, receipts().size());
    }

    @Test
    void aDatabaseWithoutReceiptsIsLeftAsItIs() {
        assertDoesNotThrow(database::upgradeReceiptPayer);
    }

    private void createLegacyReceipts() throws SQLException {
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate("create table People (id integer primary key autoincrement not null,"
                    + " nif varchar(16) not null, name varchar(80) not null, surname varchar(80) not null)");
            statement.executeUpdate("create table Members (id integer primary key autoincrement not null,"
                    + " personId integer not null)");
            statement.executeUpdate("create table Receipts (id integer primary key autoincrement not null,"
                    + " version integer not null default 1, memberId integer not null,"
                    + " courseFee varchar(200) not null, amountCents integer not null,"
                    + " issueDate varchar(10) not null, periodStart varchar(10) not null,"
                    + " periodEnd varchar(10) not null, description varchar(500) not null)");
            statement.executeUpdate("insert into People(nif, name, surname) values"
                    + " ('12345678Z', 'Grace', 'Hopper'), ('11111111H', 'Alan', 'Turing')");
            statement.executeUpdate("insert into Members(personId) values (1), (2)");
            statement.executeUpdate("insert into Receipts(memberId, courseFee, amountCents, issueDate, periodStart,"
                    + " periodEnd, description) values"
                    + " (1, 'Yoga', 3000, '2026-11-01', '2026-11-01', '2026-11-30', 'Course fees 2026-11'),"
                    + " (2, 'Pilates', 2500, '2026-11-01', '2026-11-01', '2026-11-30', 'Course fees 2026-11')");
        }
    }

    private List<Receipt> receipts() {
        try (var connection = database.getConnection()) {
            return new ReceiptGateway().findWithin(connection, NOVEMBER);
        } catch (SQLException error) {
            throw new PersistenceException("Cannot read the receipts", error);
        }
    }
}
