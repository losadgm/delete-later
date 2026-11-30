package ips103.app.persistence.sql.impl.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import ips103.app.CompositionRoot;
import ips103.app.DemoScenario;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.validation.WorkTeamCoveragePolicy;
import ips103.app.persistence.sql.impl.gateway.EmployeeGateway;
import ips103.app.persistence.sql.impl.gateway.FacilityGateway;
import ips103.app.persistence.sql.impl.SqlSchedules;

/**
 * Checks, against the database, that each scenario of the demo leaves the club as it
 * says: how many facilities have a team, and teams that cover the opening hours.
 */
class DemoScenarioSqlTest {

    @ParameterizedTest
    @EnumSource(DemoScenario.class)
    void coversTheFacilitiesTheScenarioSays(DemoScenario scenario) throws Exception {
        CompositionRoot root = new CompositionRoot();
        root.createDatabase();
        root.loadData();
        root.loadDemo(scenario);

        Database database = new Database();
        try (Connection connection = database.getConnection()) {
            try (var statement = connection.createStatement(); var rows = statement.executeQuery(
                    "select count(*) from BookingAttendees a join Bookings b on b.id=a.bookingId "
                    + "left join Passes p on p.id=a.passId where p.id is null or p.memberId<>a.memberId or p.facilityId<>b.facilityId")) {
                assertTrue(rows.next());
                assertEquals(0, rows.getInt(1), "every seeded booking uses its attendee's matching facility pass in " + scenario);
            }
            try (var statement = connection.createStatement(); var rows = statement.executeQuery("PRAGMA foreign_key_check")) {
                assertTrue(!rows.next(), "all demo foreign keys remain valid");
            }
            List<Facility> facilities = new FacilityGateway().findAll(connection);
            long staffed = facilities.stream().filter(facility -> facility.getWorkTeamId() != null).count();
            long expected = switch (scenario) {
                case STAFFED, COURSE_ENROLLMENT -> facilities.size();
                case PARTLY_STAFFED -> 1;
                case UNSTAFFED -> 0;
            };
            assertEquals(expected, staffed, "facilities with a team in " + scenario);
            EmployeeGateway employees = new EmployeeGateway();
            SqlSchedules schedules = new SqlSchedules(connection);
            for (Facility facility : facilities) {
                if (facility.getWorkTeamId() == null)
                    continue;
                List<Schedule> team = employees.findActiveByWorkTeam(connection, facility.getWorkTeamId()).stream()
                        .map(Employee::getScheduleId)
                        .map(id -> schedules.findById(id).orElseThrow()).toList();
                assertTrue(team.size() >= 2, "a team has two employees at least");
                assertTrue(WorkTeamCoveragePolicy.validate(team).isValid(),
                        "the team of " + facility.getCode() + " covers the opening hours");
            }
        }
    }
}
