package ips103.app.testing;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneId;

import ips103.app.CompositionRoot;
import ips103.app.DemoScenario;
import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.User;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.SqlCommandExecutor;
import ips103.app.persistence.sql.impl.SqlMembers;
import ips103.app.persistence.sql.impl.utils.Database;
import ips103.app.service.exceptions.BusinessException;

/** Disposable file-backed fixture; every root and command opens fresh JDBC connections. */
public final class CourseEnrollmentDemoFixture {
    private final Path file;
    public final Database database;

    private CourseEnrollmentDemoFixture(Path file) {
        this.file = file;
        database = new Database() {
            @Override public Connection getConnection() {
                try {
                    Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath());
                    try (var statement = connection.createStatement()) { statement.execute("PRAGMA foreign_keys=ON"); }
                    return connection;
                } catch (SQLException error) { throw new PersistenceException("Cannot open disposable course demo", error); }
            }
        };
    }

    public static CourseEnrollmentDemoFixture create(Path file) throws SQLException {
        var fixture = new CourseEnrollmentDemoFixture(file);
        fixture.database.createDatabase();
        fixture.database.loadData();
        // Shift membership IDs so account/member relationships cannot rely on seed IDs.
        try (var connection = fixture.database.getConnection()) {
            var padding = new Member();
            padding.setNif("padding"); padding.setName("Padding"); padding.setSurname("Test");
            padding.setEmail("padding@example.com"); padding.setAddressLine1("Test address");
            new SqlMembers(connection).save(padding);
        }
        DemoScenario.COURSE_ENROLLMENT.scripts().forEach(fixture.database::loadScript);
        return fixture;
    }

    /** Reopen storage without replaying scripts or retaining a unit of work. */
    public CourseEnrollmentDemoFixture reopen() { return new CourseEnrollmentDemoFixture(file); }

    public CompositionRoot root(String username) throws SQLException, BusinessException {
        database.upgradeCourseEnrollments(); // same startup upgrade check, without resetting history
        var root = new CompositionRoot(new SqlCommandExecutor(database));
        root.clock.set(LocalDateTime.of(2026, 11, 28, 12, 0), ZoneId.of("Europe/Madrid"));
        User user;
        try (var connection = database.getConnection(); var query = connection.prepareStatement(
                "SELECT id,version,personId,username,role FROM Users WHERE username=?")) {
            query.setString(1, username);
            try (var rows = query.executeQuery()) {
                if (!rows.next()) throw new IllegalArgumentException("Unknown demo account: " + username);
                user = new User(rows.getLong("id"), rows.getInt("version"), rows.getLong("personId"),
                        rows.getString("username"), User.Role.valueOf(rows.getString("role")));
            }
        }
        root.session.login(root.users.principalOf(user));
        return root;
    }
}
