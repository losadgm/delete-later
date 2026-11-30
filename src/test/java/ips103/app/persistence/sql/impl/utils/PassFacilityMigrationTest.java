package ips103.app.persistence.sql.impl.utils;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ips103.app.persistence.exceptions.PersistenceException;

class PassFacilityMigrationTest {
    @TempDir Path temporary;
    private Database database;
    private String url;

    @BeforeEach
    void setup() {
        url = "jdbc:sqlite:" + temporary.resolve("facilities.db");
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
    void upgradePreservesPassesReferencesSequenceAndCustomObjectsAndRunsOnce() throws Exception {
        legacy();
        database.upgradePassFacilities();
        long assigned;
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            try (var rows = statement.executeQuery("select * from Passes where id=7")) {
                assertTrue(rows.next());
                assigned = rows.getLong("facilityId");
                assertTrue(assigned == 11 || assigned == 22);
                assertEquals(3, rows.getInt("version"));
                assertEquals(4, rows.getLong("memberId"));
                assertEquals(15, rows.getInt("usesBought"));
                assertEquals(2, rows.getInt("usesLeft"));
                assertEquals("2020-01-01", rows.getString("purchasedOn"));
                assertEquals(6, rows.getLong("purchaseId"));
                assertEquals(1200, rows.getInt("paidCents"));
            }
            assertEquals(7, scalar(statement, "select passId from BookingAttendees"));
            assertEquals(80, scalar(statement, "select seq from sqlite_sequence where name='Passes'"));
            assertEquals(3, scalar(statement, "select count(*) from sqlite_master where name in ('CustomPassIndex','KeepPassDate','PassesByMemberFacility')"));
            assertThrows(SQLException.class, () -> statement.executeUpdate("update Passes set purchasedOn='2026-01-01'"));
            assertFalse(statement.executeQuery("PRAGMA foreign_key_check").next());
            statement.executeUpdate("insert into Passes(memberId,usesBought,usesLeft,purchasedOn,facilityId) values(4,5,5,'2026-11-23',11)");
            assertEquals(81, scalar(statement, "select max(id) from Passes"));
            assertThrows(SQLException.class, () -> statement.executeUpdate("update Passes set facilityId=null where id=7"));
            assertThrows(SQLException.class, () -> statement.executeUpdate("update Passes set facilityId=999 where id=7"));
        }
        database.upgradePassFacilities();
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            assertEquals(assigned, scalar(statement, "select facilityId from Passes where id=7"));
        }
        try (var files = Files.list(temporary)) {
            var backups = files.filter(path -> path.getFileName().toString().contains("before-pass-facilities")).toList();
            assertEquals(1, backups.size());
            try (var saved = DriverManager.getConnection("jdbc:sqlite:" + backups.get(0)); var statement = saved.createStatement()) {
                assertEquals(0, scalar(statement, "select count(*) from pragma_table_info('Passes') where name='facilityId'"));
                assertEquals(2, scalar(statement, "select usesLeft from Passes where id=7"));
            }
        }
    }

    @Test
    void failedForeignKeyCheckRollsBackReplacement() throws Exception {
        legacy();
        try (var connection = DriverManager.getConnection(url); var statement = connection.createStatement()) {
            statement.executeUpdate("update BookingAttendees set passId=999");
        }
        assertThrows(PersistenceException.class, database::upgradePassFacilities);
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            assertEquals(0, scalar(statement, "select count(*) from pragma_table_info('Passes') where name='facilityId'"));
            assertEquals(2, scalar(statement, "select usesLeft from Passes where id=7"));
            assertEquals(80, scalar(statement, "select seq from sqlite_sequence where name='Passes'"));
        }
    }

    @Test
    void emptyDatabaseAndFreshSchemaNeedNoMigration() throws Exception {
        database.upgradePassFacilities();
        database.createDatabase();
        database.upgradePassFacilities();
        database.upgradePassFacilities();
        try (var files = Files.list(temporary)) {
            assertEquals(0, files.filter(path -> path.getFileName().toString().contains("before-pass-facilities")).count());
        }
    }

    private void legacy() throws Exception {
        try (var connection = database.getConnection(); var s = connection.createStatement()) {
            s.executeUpdate("create table Facilities(id integer primary key)");
            s.executeUpdate("insert into Facilities values(11),(22)");
            s.executeUpdate("create table Members(id integer primary key)");
            s.executeUpdate("insert into Members values(4)");
            s.executeUpdate("create table PassPurchases(id integer primary key)");
            s.executeUpdate("insert into PassPurchases values(6)");
            s.executeUpdate("create table Passes(id integer primary key autoincrement, version integer, memberId integer references Members(id),"
                    + "usesBought integer, usesLeft integer, purchasedOn text, purchaseId integer references PassPurchases(id), paidCents integer)");
            s.executeUpdate("insert into Passes values(7,3,4,15,2,'2020-01-01',6,1200),(80,1,4,5,0,'2021-01-01',null,null)");
            s.executeUpdate("delete from Passes where id=80");
            s.executeUpdate("create table BookingAttendees(passId integer references Passes(id))");
            s.executeUpdate("insert into BookingAttendees values(7)");
            s.executeUpdate("create index CustomPassIndex on Passes(usesLeft)");
            s.executeUpdate("create trigger KeepPassDate before update of purchasedOn on Passes begin select raise(abort,'immutable date'); end");
        }
    }

    private static long scalar(java.sql.Statement statement, String sql) throws SQLException {
        try (var rows = statement.executeQuery(sql)) { assertTrue(rows.next()); return rows.getLong(1); }
    }
}
