package ips103.app.persistence.sql.impl.utils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.gateway.PersonGateway;

/**
 * Integration tests of the upgrade that lets a person object to being found, over
 * a database made before.
 */
class PeopleFindableMigrationTest {
    @TempDir
    Path temporary;
    private Database database;

    @BeforeEach
    void legacyDatabase() throws SQLException {
        String url = "jdbc:sqlite:" + temporary.resolve("legacy-people.db");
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
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate("create table People (id integer primary key autoincrement not null,"
                    + " version integer not null default 1, nif varchar(16) not null unique,"
                    + " name varchar(64) not null, surname varchar(64) not null, email varchar(128) not null,"
                    + " addressLine1 varchar(128) not null, addressLine2 varchar(128) not null default '')");
            statement.executeUpdate("insert into People(nif, name, surname, email, addressLine1) values"
                    + " ('12345678Z', 'Grace', 'Hopper', 'grace@example.com', 'Street 1')");
        }
    }

    @Test
    void everyoneStaysFindableUntilTheyObject() throws SQLException {
        database.upgradePeopleFindable();

        try (var connection = database.getConnection()) {
            PersonGateway people = new PersonGateway();
            assertTrue(people.isFindable(connection, 1));
            people.setFindable(connection, 1, false);
            assertFalse(people.isFindable(connection, 1));
            assertEquals(Set.of(1L), people.findNotFindable(connection));
        }
    }

    @Test
    void anUpgradedDatabaseIsLeftAsItIs() {
        database.upgradePeopleFindable();

        assertDoesNotThrow(database::upgradePeopleFindable);
    }
}
