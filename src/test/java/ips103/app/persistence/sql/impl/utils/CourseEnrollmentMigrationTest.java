package ips103.app.persistence.sql.impl.utils;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ips103.app.persistence.exceptions.PersistenceException;

class CourseEnrollmentMigrationTest {
    @TempDir Path temporary;
    private Database database;
    private String url;

    @BeforeEach void setup() {
        url = "jdbc:sqlite:" + temporary.resolve("enrollment-migration.db");
        database = new Database() {
            @Override public Connection getConnection() {
                try {
                    Connection opened = DriverManager.getConnection(url);
                    try (var s = opened.createStatement()) { s.execute("PRAGMA foreign_keys=ON"); }
                    return opened;
                } catch (SQLException error) { throw new PersistenceException("Cannot open test database", error); }
            }
        };
    }

    @Test void preservesRecordsReferencesSequenceCustomObjectsAndCreatesOneVerifiedBackup() throws Exception {
        legacy();
        database.upgradeCourseEnrollments();
        database.upgradeCourseEnrollments();
        try (var connection = database.getConnection(); var s = connection.createStatement()) {
            assertEquals("7|3|4|5|2026-09-01|active", text(s,
                    "select id||'|'||version||'|'||memberId||'|'||courseId||'|'||enrolledOn||'|'||coalesce(cancelledOn,'active') from Enrollments"));
            assertEquals(7, scalar(s, "select enrollmentId from EnrollmentReferences"));
            assertEquals("3500|2026-09", text(s, "select amountCents||'|'||period from Receipts"));
            assertEquals(80, scalar(s, "select seq from sqlite_sequence where name='Enrollments'"));
            assertEquals(4, scalar(s, "select count(*) from sqlite_master where name in"
                    + " ('CustomEnrollmentIndex','KeepEnrollmentDate','EnrollmentsByCourse','OneActiveCourseEnrollment')"));
            assertThrows(SQLException.class, () -> s.executeUpdate("update Enrollments set enrolledOn='2026-10-01' where id=7"));
            assertThrows(SQLException.class, () -> s.executeUpdate("insert into Enrollments(memberId,courseId,enrolledOn) values(4,5,'2026-10-01')"));
            s.executeUpdate("update Enrollments set cancelledOn='2026-09-30',version=version+1 where id=7");
            s.executeUpdate("insert into Enrollments(memberId,courseId,enrolledOn) values(4,5,'2026-10-01')");
            assertEquals(81, scalar(s, "select max(id) from Enrollments"));
            assertEquals(2, scalar(s, "select count(*) from Enrollments"));
            s.executeUpdate("insert into CourseWaitingList(memberId,courseId,joinedOn) values(6,5,'2026-10-01')");
            assertThrows(SQLException.class, () -> s.executeUpdate("insert into CourseWaitingList(memberId,courseId,joinedOn) values(6,5,'2026-10-02')"));
            assertThrows(SQLException.class, () -> s.executeUpdate("insert into CourseWaitingList(memberId,courseId,joinedOn) values(999,5,'2026-10-02')"));
            assertFalse(s.executeQuery("PRAGMA foreign_key_check").next());
        }
        try (var files = Files.list(temporary)) {
            var backups = files.filter(p -> p.getFileName().toString().contains("before-course-enrollments")).toList();
            assertEquals(1, backups.size());
            try (var saved = DriverManager.getConnection("jdbc:sqlite:" + backups.get(0)); var s = saved.createStatement()) {
                assertEquals("ok", text(s, "PRAGMA integrity_check"));
                assertEquals(0, scalar(s, "select count(*) from pragma_table_info('Enrollments') where name='cancelledOn'"));
                assertEquals(3, scalar(s, "select version from Enrollments where id=7"));
                assertEquals(3500, scalar(s, "select amountCents from Receipts"));
            }
        }
    }

    @Test void failedIntegrityCheckRollsBackHistoryQueueSequenceAndCustomObjects() throws Exception {
        legacy();
        try (var connection = DriverManager.getConnection(url); var s = connection.createStatement()) {
            s.executeUpdate("update EnrollmentReferences set enrollmentId=999");
        }
        assertThrows(PersistenceException.class, database::upgradeCourseEnrollments);
        try (var connection = database.getConnection(); var s = connection.createStatement()) {
            assertEquals(0, scalar(s, "select count(*) from pragma_table_info('Enrollments') where name='cancelledOn'"));
            assertEquals(0, scalar(s, "select count(*) from sqlite_master where name in ('CourseWaitingList','EnrollmentsUpgrade','OneActiveCourseEnrollment')"));
            assertEquals(80, scalar(s, "select seq from sqlite_sequence where name='Enrollments'"));
            assertEquals(3, scalar(s, "select version from Enrollments where id=7"));
            assertEquals(999, scalar(s, "select enrollmentId from EnrollmentReferences"));
            assertEquals(2, scalar(s, "select count(*) from sqlite_master where name in ('CustomEnrollmentIndex','KeepEnrollmentDate')"));
            assertThrows(SQLException.class, () -> s.executeUpdate("insert into Enrollments(memberId,courseId,enrolledOn) values(4,5,'2026-10-01')"));
        }
    }

    @Test void preservesHighWaterMarkWhenNoEnrollmentRowsRemain() throws Exception {
        legacy();
        try (var connection = database.getConnection(); var s = connection.createStatement()) {
            s.executeUpdate("delete from EnrollmentReferences");
            s.executeUpdate("delete from Enrollments");
        }
        database.upgradeCourseEnrollments();
        try (var connection = database.getConnection(); var s = connection.createStatement()) {
            s.executeUpdate("insert into Enrollments(memberId,courseId,enrolledOn) values(4,5,'2026-10-01')");
            assertEquals(81, scalar(s, "select id from Enrollments"));
        }
    }

    @Test void emptyAndFreshDatabasesNeedNoUpgradeOrBackupAndCanBeResetRepeatedly() throws Exception {
        database.upgradeCourseEnrollments();
        database.createDatabase();
        database.upgradeCourseEnrollments();
        database.upgradeCourseEnrollments();
        database.createDatabase();
        try (var files = Files.list(temporary)) {
            assertEquals(0, files.filter(p -> p.getFileName().toString().contains("before-course-enrollments")).count());
        }
    }

    @Test void refusesAnIncompleteSchemaRatherThanReportingMigrationSuccess() throws Exception {
        database.createDatabase();
        try (var connection = database.getConnection(); var s = connection.createStatement()) {
            s.executeUpdate("drop table CourseWaitingList");
        }
        assertThrows(PersistenceException.class, database::upgradeCourseEnrollments);
    }

    private void legacy() throws Exception {
        try (var connection = database.getConnection(); var s = connection.createStatement()) {
            s.executeUpdate("create table Members(id integer primary key)");
            s.executeUpdate("insert into Members values(4),(6)");
            s.executeUpdate("create table Courses(id integer primary key)");
            s.executeUpdate("insert into Courses values(5)");
            s.executeUpdate("create table Enrollments(id integer primary key autoincrement not null, version integer not null default 1,"
                    + "memberId integer not null references Members(id), courseId integer not null references Courses(id),"
                    + "enrolledOn varchar(10) not null, unique(memberId,courseId))");
            s.executeUpdate("create index EnrollmentsByCourse on Enrollments(courseId)");
            s.executeUpdate("insert into Enrollments values(7,3,4,5,'2026-09-01'),(80,1,6,5,'2026-09-02')");
            s.executeUpdate("delete from Enrollments where id=80");
            s.executeUpdate("create table EnrollmentReferences(enrollmentId integer references Enrollments(id))");
            s.executeUpdate("insert into EnrollmentReferences values(7)");
            s.executeUpdate("create table Receipts(amountCents integer, period text)");
            s.executeUpdate("insert into Receipts values(3500,'2026-09')");
            s.executeUpdate("create index CustomEnrollmentIndex on Enrollments(enrolledOn)");
            s.executeUpdate("create trigger KeepEnrollmentDate before update of enrolledOn on Enrollments begin select raise(abort,'immutable date'); end");
        }
    }

    private static long scalar(Statement s, String sql) throws SQLException { return Long.parseLong(text(s, sql)); }
    private static String text(Statement s, String sql) throws SQLException {
        try (var rows = s.executeQuery(sql)) { assertTrue(rows.next()); return rows.getString(1); }
    }
}
