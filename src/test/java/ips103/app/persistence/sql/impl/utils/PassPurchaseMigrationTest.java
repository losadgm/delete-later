package ips103.app.persistence.sql.impl.utils;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ips103.app.persistence.exceptions.PersistenceException;

class PassPurchaseMigrationTest {
    @TempDir Path temporary;
    private Database database;
    private String url;

    @BeforeEach
    void setup() {
        url = "jdbc:sqlite:" + temporary.resolve("legacy.db");
        database = new Database() {
            @Override public Connection getConnection() {
                try {
                    var connection = DriverManager.getConnection(url);
                    try (var statement = connection.createStatement()) { statement.execute("PRAGMA foreign_keys=ON"); }
                    return connection;
                } catch (SQLException error) { throw new IllegalStateException(error); }
            }
        };
    }

    @Test
    void preservesRowsReferencesSequencesAndCustomObjectsAndBacksUpOnlyOnce() throws Exception {
        legacy();
        database.upgradePassPurchases();
        database.upgradePassPurchases();
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            assertEquals("7|3|4|15|2|2020-01-01", scalar(statement,
                    "select id||'|'||version||'|'||memberId||'|'||usesBought||'|'||usesLeft||'|'||purchasedOn from Passes"));
            assertEquals("7", scalar(statement, "select passId from BookingAttendees"));
            assertEquals("STANDARD|0|0", scalar(statement, "select category||'|'||familyEligible||'|'||active from Members"));
            assertEquals("1", scalar(statement, "select purchaseId is null and paidCents is null from Passes"));
            assertEquals("1", scalar(statement, "select count(*) from sqlite_master where name='CustomPassIndex'"));
            assertEquals("1", scalar(statement, "select count(*) from sqlite_master where name='KeepPassDate'"));
            assertEquals("80", scalar(statement, "select seq from sqlite_sequence where name='Passes'"));
            assertFalse(statement.executeQuery("PRAGMA foreign_key_check").next());
            statement.executeUpdate("insert into Passes(memberId,usesBought,usesLeft,purchasedOn) values(4,5,5,'2026-11-22')");
            assertEquals("81", scalar(statement, "select max(id) from Passes"));
        }
        List<Path> backups;
        try (var files = Files.list(temporary)) {
            backups = files.filter(p -> p.getFileName().toString().contains("before-pass-purchases")).toList();
        }
        assertEquals(1, backups.size());
        try (var saved = DriverManager.getConnection("jdbc:sqlite:" + backups.get(0)); var statement = saved.createStatement()) {
            assertEquals("ok", scalar(statement, "PRAGMA integrity_check"));
            assertEquals("0", scalar(statement, "select count(*) from pragma_table_info('Passes') where name='paidCents'"));
            assertEquals("2", scalar(statement, "select usesLeft from Passes where id=7"));
        }
    }

    @Test
    void freshSchemaAndEmptyDatabaseNeedNoUpgradeOrBackup() throws Exception {
        database.upgradePassPurchases();
        database.createDatabase();
        database.upgradePassPurchases();
        database.upgradePassPurchases();
        database.createDatabase(); // drop order remains valid after the new tables exist
        try (var files = Files.list(temporary)) {
            assertEquals(0, files.filter(p -> p.getFileName().toString().contains("before-pass-purchases")).count());
        }
    }

    @Test
    void resumesPartiallyAddedColumnsWithoutLosingStoredEligibility() throws Exception {
        legacy();
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate("alter table Members add column category text not null default 'STANDARD'");
            statement.executeUpdate("update Members set category='SENIOR'");
        }
        database.upgradePassPurchases();
        database.upgradePassPurchases();
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            assertEquals("SENIOR|0", scalar(statement, "select category||'|'||familyEligible from Members"));
            assertEquals("1", scalar(statement, "select count(*) from pragma_table_info('Passes') where name='paidCents'"));
        }
    }

    @Test
    void failedForeignKeyCheckRollsBackAllSchemaChanges() throws Exception {
        legacy();
        try (var connection = DriverManager.getConnection(url); var statement = connection.createStatement()) {
            statement.executeUpdate("update BookingAttendees set passId=999");
        }
        assertThrows(PersistenceException.class, database::upgradePassPurchases);
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            assertEquals("0", scalar(statement, "select count(*) from sqlite_master where name='PassPurchases'"));
            assertEquals("0", scalar(statement, "select count(*) from pragma_table_info('Members') where name='category'"));
            assertEquals("0", scalar(statement, "select count(*) from pragma_table_info('Passes') where name='paidCents'"));
            assertEquals("999", scalar(statement, "select passId from BookingAttendees"));
        }
    }

    private void legacy() throws Exception {
        try (var connection = database.getConnection(); var s = connection.createStatement()) {
            s.executeUpdate("create table Members(id integer primary key, version integer default 1, active integer default 1)");
            s.executeUpdate("create table Passes(id integer primary key autoincrement, version integer default 1,"
                    + "memberId integer references Members(id), usesBought integer, usesLeft integer, purchasedOn text)");
            s.executeUpdate("create table BookingAttendees(id integer primary key, passId integer references Passes(id))");
            s.executeUpdate("create index CustomPassIndex on Passes(usesLeft)");
            s.executeUpdate("create trigger KeepPassDate before update of purchasedOn on Passes begin select raise(abort,'immutable date'); end");
            s.executeUpdate("insert into Members values(4,3,0)");
            s.executeUpdate("insert into Passes values(7,3,4,15,2,'2020-01-01')");
            s.executeUpdate("insert into Passes values(80,1,4,5,0,'2021-01-01')");
            s.executeUpdate("delete from Passes where id=80");
            s.executeUpdate("insert into BookingAttendees values(9,7)");
        }
    }

    private static String scalar(java.sql.Statement statement, String sql) throws SQLException {
        try (var rows = statement.executeQuery(sql)) { assertTrue(rows.next()); return rows.getString(1); }
    }
}
