package ips103.app.persistence.sql.impl.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.value.LeaveRequestType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.EnumSource;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Ticket;
import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.value.TicketType;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.SqlCommandExecutor;
import ips103.app.persistence.sql.impl.gateway.EmployeeGateway;
import ips103.app.persistence.sql.impl.SqlSchedules;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.exceptions.BusinessException;

/**
 * Tests of the scripts of the database: they have to leave the same database
 * whichever order they are loaded in, and the script that fails has to leave
 * nothing behind.
 */
class DatabaseTest {
    /** Every hour of every slot of the active bookings, as a table {@code hours} to query. */
    private static final String ACTIVE_HOURS = "with recursive hours(facilityId, kind, hour, slotEnd) as"
            + " (select b.facilityId, b.kind, s.startsAt, s.endsAt from BookingSlots s join Bookings b"
            + " on b.id = s.bookingId where b.status = 'ACTIVE'"
            + " union all select facilityId, kind, strftime('%Y-%m-%dT%H:%M:%S', hour, '+1 hour'), slotEnd from hours"
            + " where strftime('%Y-%m-%dT%H:%M:%S', hour, '+1 hour') < slotEnd) ";

    private static final List<String> TABLES = List.of("Schedules", "People", "Employees", "Members", "Users",
            "WorkPeriods",
            "Facilities", "WorkTeams", "LeaveRequests", "Tickets", "TicketReporters", "TicketComments",
            "TicketHistory", "PassPurchases", "Passes", "Bookings", "BookingAttendees", "BookingSlots");

    private Database database;
    private Connection connection;
    @TempDir
    Path temporary;

    @BeforeEach
    void createTheSchema() {
        String url = "jdbc:sqlite:" + temporary.resolve("scripts.db");
        database = new Database() {
            @Override
            public Connection getConnection() {
                try {
                    Connection opened = DriverManager.getConnection(url);
                    try (Statement statement = opened.createStatement()) {
                        statement.execute("PRAGMA foreign_keys = ON");
                    }
                    return opened;
                } catch (SQLException error) {
                    throw new PersistenceException("Cannot open test database", error);
                }
            }
        };
        database.createDatabase();
        connection = database.getConnection();
    }

    @AfterEach
    void closeTheConnection() throws Exception {
        if (connection != null)
            connection.close();
    }

    @Test
    void leavesTheSameDataInAnyOrder() {
        database.loadData();
        database.loadDemo();
        Map<String, Integer> initialFirst = rows();

        database.createDatabase();
        database.loadDemo();
        database.loadData();

        assertEquals(initialFirst, rows(), "the order of the scripts does not change what they load");
    }

    @Test
    void keepsTheIdsOfEveryTableWithoutHoles() {
        database.loadData();
        database.loadDemo();

        TABLES.stream().filter(table -> !table.equals("TicketReporters"))
                .forEach(table -> assertEquals(0, count("select max(id) - min(id) + 1 - count(*) from " + table),
                        "the ids of " + table + " follow each other"));
    }

    @Test
    void keepsThePersonalDataOfEveryEmployeeInItsPerson() {
        database.loadData();
        database.loadDemo();

        assertEquals(0, count("select count(*) from Employees e where not exists"
                + " (select 1 from People p where p.id = e.personId)"),
                "every employee has its person");
        assertEquals(count("select count(*) from Employees"), count("select count(distinct personId) from Employees"),
                "no two employees share a person");
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void givesEachAccountToAPersonWhoseRolesMatchIt(boolean initialFirst) {
        if (initialFirst) {
            database.loadData();
            database.loadDemo();
        } else {
            database.loadDemo();
            database.loadData();
        }

        assertEquals(3, count("select count(*) from Users where role = 'ADMIN'"),
                "the initial data hold one administrator and the demo two more");
        assertEquals(2, count("select count(*) from Users u join People p on p.id = u.personId"
                + " where u.role = 'ADMIN' and p.email in ('admin1@example.com', 'admin2@example.com')"),
                "the administrators of the demo are two people of their own");
        assertEquals(0, count("select count(*) from Employees a join People pa on pa.id = a.personId,"
                + " Employees e join People pe on pe.id = e.personId"
                + " where pa.email in ('admin1@example.com', 'admin2@example.com') and pe.email like 'employee%'"
                + " and a.id > e.id"),
                "the administrators of the demo come before its employees");
        assertEquals(0, count("select count(*) from Users u where u.role in ('OPERATOR', 'ADMIN') and not exists"
                + " (select 1 from Employees e where e.personId = u.personId)"),
                "every operator account belongs to an employee");
        assertEquals(0, count("select count(*) from Users u where u.role = 'MEMBER' and (not exists"
                + " (select 1 from Members m where m.personId = u.personId) or exists"
                + " (select 1 from Employees e where e.personId = u.personId))"),
                "every member account belongs to a member who is not an employee");
        assertTrue(count("select count(*) from Users where role = 'MEMBER'") > 0, "some members log in");
        assertTrue(count("select count(*) from Employees e where not exists"
                + " (select 1 from Users u where u.personId = e.personId)") > 0,
                "not every employee has an account");
        assertTrue(count("select count(*) from Members m where exists"
                + " (select 1 from Employees e where e.personId = m.personId)") > 0,
                "some employees are also members, with a single person");
        assertTrue(count("select count(*) from Members") > count("select count(*) from Employees"),
                "the facilities have more members than employees");
        assertEquals(0, count("select count(*) from Users u where u.role in ('OPERATOR', 'ADMIN')"
                + " and u.username <> 'admin' and not exists (select 1 from Members m where m.personId = u.personId)"),
                "every operator of the demo is also a member");
        assertEquals(0, count("select count(*) from Users u join Members m on m.personId = u.personId"
                + " where u.username = 'admin'"), "the system administrator is not a member");
        assertEquals(0, count("select count(*) from Users u join Members m on m.personId = u.personId"
                + " join People p on p.id = u.personId where p.email = 'member4@example.com' and exists"
                + " (select 1 from Passes s where s.memberId = m.id)"), "member4 has no pass, to try a refusal");
        assertTrue(count("select count(distinct memberId) from Passes") > 100,
                "most members hold a pass, so a group is easy to put together");
        assertTrue(count("select count(*) from Members m where not exists (select 1 from Passes s"
                + " where s.memberId = m.id)") >= 20, "and some hold none, to try a refusal");
        assertEquals(51, count("select coalesce(sum(s.usesLeft), 0) from Passes s join Members m on m.id = s.memberId"
                + " join People p on p.id = m.personId where p.email in ('member1@example.com', 'member2@example.com',"
                + " 'member3@example.com', 'member4@example.com', 'member5@example.com', 'employee5@example.com',"
                + " 'employee6@example.com')"),
                "the original 46 uses plus three 5-use facility bundles, less 10 active booking charges");
        assertEquals(8, count("select count(*) from Bookings b join Members m on m.id = b.bookerId"
                + " join People p on p.id = m.personId where p.email in ('member1@example.com', 'member2@example.com',"
                + " 'member3@example.com', 'member4@example.com', 'member5@example.com', 'employee5@example.com',"
                + " 'employee6@example.com')"), "eight bookings of the people who sign in tell a case each");
        assertEquals(List.of("2026-06", "2026-07", "2026-08", "2026-09", "2026-10", "2026-11"),
                strings("select distinct substr(startsAt, 1, 7) from Bookings where kind = 'INDIVIDUAL'"
                        + " and status = 'ACTIVE' order by 1"),
                "six months of bookings, so the dashboard compares a month with the one before");
        assertEquals(List.of("2026-05", "2026-06", "2026-07", "2026-08", "2026-09", "2026-10", "2026-11"),
                strings("select distinct substr(purchasedAt, 1, 7) from PassPurchases order by 1"),
                "and passes sold every month, from May, when the regulars bought their first one");
        assertEquals(0, count("select count(*) from PassPurchases where strftime('%w', purchasedAt) = '0'"),
                "no pass is sold on a Sunday, when the club is closed");
        assertEquals(224, count("select count(*) from Bookings where kind = 'INDIVIDUAL' and status = 'ACTIVE'"
                + " and startsAt >= '2026-11-04' and startsAt < '2026-11-08'"),
                "and a crowd of individual bookings fills the gym and the pool from the 4th to the 7th");
        assertEquals(0, count("select count(*) from BookingSlots where strftime('%w', startsAt) = '0'"),
                "no booking falls on a Sunday, when the club is closed");
        assertEquals(0, count("select count(*) from BookingAttendees a join Passes s on s.id = a.passId"
                + " where s.memberId <> a.memberId"), "every attendee pays from their own pass");
        assertEquals(0, count("select count(*) from Bookings b join BookingSlots s on s.bookingId = b.id"
                + " join Bookings o on o.facilityId = b.facilityId and o.id <> b.id"
                + " join BookingSlots t on t.bookingId = o.id and t.startsAt < s.endsAt and t.endsAt > s.startsAt"
                + " where b.status = 'ACTIVE' and o.status = 'ACTIVE' and b.kind = 'GROUP'"),
                "a group has its facility to itself");
        assertEquals(0, count(ACTIVE_HOURS + "select count(*) from (select h.facilityId from hours h"
                + " join Facilities f on f.id = h.facilityId group by h.facilityId, h.hour"
                + " having count(*) > max(f.capacity))"), "individual bookings share an hour while there are places");
        assertTrue(count(ACTIVE_HOURS + "select count(*) from (select h.facilityId from hours h"
                + " where h.kind = 'INDIVIDUAL' group by h.facilityId, h.hour having count(*) > 1)") >= 20,
                "and many hours are shared, so the window shows the places taken");
        assertEquals(5, count(ACTIVE_HOURS + "select count(*) from (select h.facilityId from hours h"
                + " join Facilities f on f.id = h.facilityId group by h.facilityId, h.hour"
                + " having count(*) = max(f.capacity))"), "five hours of the gym and the pool are full, one or two each day");
        assertEquals(0, count("select count(*) from Bookings b join BookingAttendees a on a.bookingId = b.id"
                + " join Members m on m.id = a.memberId join People p on p.id = m.personId"
                + " where p.email = 'member1@example.com' and b.status = 'ACTIVE'"
                + " and b.startsAt > '2026-11-03T08:00:00' and b.startsAt < '2026-11-08T20:00:00'"),
                "member1 can book any of those days, so the places taken are what limits them");
        assertEquals(0, count("select count(*) from Bookings b join BookingAttendees a on a.bookingId = b.id"
                + " join BookingAttendees x on x.memberId = a.memberId and x.bookingId < b.id"
                + " join Bookings o on o.id = x.bookingId where b.status = 'ACTIVE' and o.status = 'ACTIVE'"
                + " and abs(julianday(b.startsAt) - julianday(o.startsAt)) < 1"),
                "no member attends two active bookings less than 24 hours apart");
        assertEquals(0, count("select count(*) from Bookings b where not exists (select 1 from BookingAttendees a"
                + " where a.bookingId = b.id and a.memberId = b.bookerId)"), "every booker attends their booking");
        assertEquals(0, count("select count(*) from BookingSlots where substr(startsAt, 15) <> '00:00'"
                + " or substr(endsAt, 15) <> '00:00' or endsAt <= startsAt"),
                "every slot of a booking takes whole hours, from the hour to the hour");
        assertEquals(0, count("select count(*) from (select bookingId from BookingSlots group by bookingId"
                + " having sum(round((julianday(endsAt) - julianday(startsAt)) * 24 * 60)) > 120)"),
                "the slots of a booking add up to two hours at most");
        assertEquals(0, count("select count(*) from BookingSlots s join BookingSlots t on t.bookingId = s.bookingId"
                + " and t.id <> s.id and t.startsAt = s.endsAt"), "time without a break is one slot: no two touch");
        assertEquals(2, count("select count(*) from BookingSlots where"
                + " round((julianday(endsAt) - julianday(startsAt)) * 24 * 60) = 120 and bookingId in"
                + " (select id from Bookings where startsAt < '2026-11-04' or startsAt >= '2026-11-08')"),
                "the two groups of the demo take two hours together, each one slot");
        assertEquals(0, count("select count(*) from Bookings b where b.startsAt <> (select min(s.startsAt)"
                + " from BookingSlots s where s.bookingId = b.id) or exists (select 1 from BookingSlots s"
                + " where s.bookingId = b.id and substr(s.startsAt, 1, 10) <> substr(b.startsAt, 1, 10))"),
                "a booking starts with its first slot and takes them on its day");
        assertEquals(10, count("select count(*) from Bookings b where (select max(s.startsAt) from BookingSlots s"
                + " where s.bookingId = b.id) > strftime('%Y-%m-%dT%H:%M:%S', b.startsAt, '+1 hour')"),
                "some bookings take two hours apart");
        assertEquals(0, count("select count(*) from Bookings b join Facilities f on f.id = b.facilityId"
                + " where f.capacity is not null and f.capacity < (select count(*) from BookingAttendees a"
                + " where a.bookingId = b.id)"), "no booking has more attendees than its facility holds");
        assertEquals(List.of("Gym:20", "Swimming pool:25", "Padel court:4", "Football court:32"),
                facilitiesWithCapacity(), "every facility of the initial data has its capacity");
        assertEquals(0, count("select count(*) from Bookings where updatedAt < createdAt or createdAt > startsAt"),
                "a booking is made before it starts, and changes after it is made");
        List<String> byStart = bookingsOfMember1("startsAt");
        assertTrue(!byStart.equals(bookingsOfMember1("createdAt")) && !byStart.equals(bookingsOfMember1("updatedAt"))
                && !bookingsOfMember1("createdAt").equals(bookingsOfMember1("updatedAt")),
                "the bookings of member1 sort differently by date, by creation and by last change");
    }

    /** The first column of every row of a query, as text. */
    private List<String> strings(String sql) {
        List<String> values = new java.util.ArrayList<>();
        try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery(sql)) {
            while (result.next())
                values.add(result.getString(1));
        } catch (SQLException error) {
            throw new IllegalStateException("Cannot run " + sql, error);
        }
        return values;
    }

    /** The facilities with their capacity, in the order they were made. */
    private List<String> facilitiesWithCapacity() {
        List<String> facilities = new java.util.ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("select name, capacity from Facilities order by id")) {
            while (result.next())
                facilities.add(result.getString(1) + ":" + result.getInt(2));
        } catch (SQLException error) {
            throw new IllegalStateException("Cannot read the facilities", error);
        }
        return facilities;
    }

    /** The bookings member1 attends, by their start, sorted by a column, the latest first. */
    private List<String> bookingsOfMember1(String column) {
        String sql = "select b.startsAt from Bookings b join BookingAttendees a on a.bookingId = b.id"
                + " join Members m on m.id = a.memberId join People p on p.id = m.personId"
                + " where p.email = 'member1@example.com' order by b." + column + " desc";
        List<String> starts = new java.util.ArrayList<>();
        try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery(sql)) {
            while (result.next())
                starts.add(result.getString(1));
        } catch (SQLException error) {
            throw new IllegalStateException("Cannot run " + sql, error);
        }
        return starts;
    }

    @Test
    void leavesNothingBehindWhenAScriptFails() {
        database.loadData();
        Map<String, Integer> before = rows();

        assertThrows(PersistenceException.class, database::loadData, "the initial data can only be loaded once");

        assertEquals(before, rows(), "the script that failed left nothing behind");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = { "", "OTHER" })
    void rejectsMissingOrUnknownLeaveCategories(String type) throws Exception {
        database.loadData();
        long employeeId = count("select min(id) from Employees");
        try (var statement = connection.prepareStatement(
                "insert into LeaveRequests(employeeId, startDate, endDate, status, type) values (?, ?, ?, ?, ?)")) {
            statement.setLong(1, employeeId);
            statement.setString(2, "2026-10-19");
            statement.setString(3, "2026-10-19");
            statement.setString(4, "PENDING");
            statement.setString(5, type);
            assertThrows(SQLException.class, () -> statement.executeUpdate());
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void supportsPtoWithEitherScriptOrder(boolean initialFirst) throws Exception {
        if (initialFirst) {
            database.loadData();
            database.loadDemo();
        } else {
            database.loadDemo();
            database.loadData();
        }

        assertEquals(4, count("select count(*) from Facilities"));
        // The demo alone gives no facility a team: its scenarios do, or the administrator.
        assertEquals(0, count("select count(*) from WorkTeams"));
        assertEquals(0, count("select count(*) from Employees where workTeamId is not null"));
        assertEquals(0, count("select count(*) from Facilities where workTeamId is not null"));
        long employeeId = count(
                "select e.id from Employees e join Users u on u.personId = e.personId where u.role = 'ADMIN'");
        CompositionRoot root = new CompositionRoot(new SqlCommandExecutor(database));
        root.session.login(Principal.fromEmployee(
                new ips103.app.domain.entity.User(0, 1, 0, "user", ips103.app.domain.entity.User.Role.ADMIN), employeeId));
        long first = employeeIdOf("employee14@example.com");
        long second = employeeIdOf("employee15@example.com");
        long third = employeeIdOf("employee16@example.com");
        long fourth = employeeIdOf("employee17@example.com");
        // The demo leaves these employees and Reception without a team; together they
        // cover every working day, which is what a team has to do.
        createTeam(root, List.of(employeeId, first, second, third, fourth),
                count("select id from Facilities where name = 'Gym'"));
        java.time.LocalDate tuesday = java.time.LocalDate.of(2026, 10, 20);
        var request = root.timeOffRequests.requestTimeOff(employeeId, tuesday, tuesday, LeaveRequestType.VACATION);

        assertEquals(21, root.timeOffRequests.remainingDays(employeeId, 2026, LeaveRequestType.VACATION));
        var personal = root.timeOffRequests.requestTimeOff(employeeId, tuesday.plusDays(1), tuesday.plusDays(1),
                LeaveRequestType.PERSONAL);
        assertEquals(LeaveRequestType.PERSONAL, root.timeOffRequests.requestsOf(employeeId).stream()
                .filter(row -> row.getId() == personal.getId()).findFirst().orElseThrow().getType());
        assertEquals(9, root.timeOffRequests.remainingDays(employeeId, 2026, LeaveRequestType.PERSONAL));
        assertEquals(21, root.timeOffRequests.remainingDays(employeeId, 2026, LeaveRequestType.VACATION));
        root.timeOffRequests.cancelRequest(employeeId, request.getId(), request.getVersion());
        assertEquals(22, root.timeOffRequests.remainingDays(employeeId, 2026, LeaveRequestType.VACATION));
        assertEquals(9, root.timeOffRequests.remainingDays(employeeId, 2026, LeaveRequestType.PERSONAL));
        root.timeOffRequests.cancelRequest(employeeId, personal.getId(), personal.getVersion());
        assertEquals(10, root.timeOffRequests.remainingDays(employeeId, 2026, LeaveRequestType.PERSONAL));
        assertEquals(7, count("select count(*) from LeaveRequests"));
        assertEquals(2, count("select count(*) from LeaveRequests where type = 'PERSONAL'"));
        assertEquals(5, count("select count(*) from LeaveRequests where type = 'VACATION'"));
    }

    @ParameterizedTest
    @EnumSource(LeaveRequestType.class)
    void persistsSeparateLimitsAndCrossYearBalancesAcrossServiceInstances(LeaveRequestType type) throws Exception {
        database.loadData();
        database.loadDemo();
        assertEquals(0, count("select count(*) from pragma_table_info('Employees') where name = 'ptoDaysPerYear'"));
        long employeeId = count(
                "select e.id from Employees e join Users u on u.personId = e.personId where u.role = 'ADMIN'");
        CompositionRoot root = ptoRoot(employeeId);
        createTeam(root, List.of(employeeId, employeeIdOf("employee14@example.com"), employeeIdOf("employee15@example.com"),
                employeeIdOf("employee16@example.com"), employeeIdOf("employee17@example.com")),
                count("select id from Facilities where name = 'Gym'"));
        LeaveRequestType other = type == LeaveRequestType.PERSONAL ? LeaveRequestType.VACATION : LeaveRequestType.PERSONAL;
        int allowance = type == LeaveRequestType.PERSONAL ? 10 : 22;
        LocalDate first = LocalDate.of(2026, 1, 5);
        var schedule = new SqlSchedules(connection).findById(root.employees.currentEmployee().getScheduleId())
                .orElseThrow();
        var weekdays = schedule.getPeriods().stream().map(period -> period.getDay()).toList();
        var workingDays = first.datesUntil(first.plusDays(60))
                .filter(day -> weekdays.contains(day.getDayOfWeek())).toList();
        LocalDate last = workingDays.get(allowance - 1);
        LocalDate next = workingDays.get(allowance);
        var full = root.timeOffRequests.requestTimeOff(employeeId, first, last, type);

        CompositionRoot reopened = ptoRoot(employeeId);
        assertEquals(0, reopened.timeOffRequests.remainingDays(employeeId, 2026, type));
        BusinessException error = assertThrows(BusinessException.class,
                () -> reopened.timeOffRequests.requestTimeOff(employeeId, next, next, type));
        assertEquals(List.of("timeOff.allowance.exceeded"), error.validation().orElseThrow().errors().stream()
                .map(rule -> rule.code()).toList());
        assertEquals(1, reopened.timeOffRequests.requestsOf(employeeId).size());
        var single = reopened.timeOffRequests.requestTimeOff(employeeId, next, next, other);
        reopened.timeOffRequests.cancelRequest(employeeId, full.getId(), full.getVersion());
        assertEquals(allowance, root.timeOffRequests.remainingDays(employeeId, 2026, type));
        assertEquals(other.daysPerYear() - 1, root.timeOffRequests.remainingDays(employeeId, 2026, other));

        var crossYear = root.timeOffRequests.requestTimeOff(employeeId, LocalDate.of(2026, 12, 30),
                LocalDate.of(2027, 1, 4), type);
        assertEquals(allowance - 2, reopened.timeOffRequests.remainingDays(employeeId, 2026, type));
        assertEquals(allowance - 2, reopened.timeOffRequests.remainingDays(employeeId, 2027, type));
        reopened.timeOffRequests.cancelRequest(employeeId, crossYear.getId(), crossYear.getVersion());
        reopened.timeOffRequests.cancelRequest(employeeId, single.getId(), single.getVersion());
        assertEquals(allowance, root.timeOffRequests.remainingDays(employeeId, 2026, type));
        assertEquals(allowance, root.timeOffRequests.remainingDays(employeeId, 2027, type));
        assertEquals(other.daysPerYear(), root.timeOffRequests.remainingDays(employeeId, 2026, other));
        assertTrue(root.timeOffRequests.requestsOf(employeeId).isEmpty());
    }

    private CompositionRoot ptoRoot(long employeeId) {
        CompositionRoot root = new CompositionRoot(new SqlCommandExecutor(database));
        root.session.login(Principal.fromEmployee(
                new ips103.app.domain.entity.User(0, 1, 0, "user", ips103.app.domain.entity.User.Role.ADMIN), employeeId));
        return root;
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void assignsAndMergesTicketsWithEitherScriptOrder(boolean initialFirst) throws Exception {
        if (initialFirst) {
            database.loadData();
            database.loadDemo();
        } else {
            database.loadDemo();
            database.loadData();
        }

        CompositionRoot root = new CompositionRoot(new SqlCommandExecutor(database));
        LocalDateTime now = LocalDateTime.of(2026, 10, 20, 9, 0);
        root.clock.set(now, ZoneOffset.UTC);
        long authorId = count(
                "select e.id from Employees e join Users u on u.personId = e.personId where u.role = 'ADMIN'");
        root.session.login(Principal.fromEmployee(
                new ips103.app.domain.entity.User(0, 1, 0, "user", ips103.app.domain.entity.User.Role.ADMIN), authorId));
        long facilityId = root.tickets.listFacilities().stream()
                .filter(facility -> facility.getName().equals("Gym"))
                .findFirst().orElseThrow().getId();
        long assigneeId = employeeIdOf("employee14@example.com");
        long reporterId = employeeIdOf("employee15@example.com");
        long thirdId = employeeIdOf("employee16@example.com");
        long fourthId = employeeIdOf("employee17@example.com");
        long teamId = createTeam(root, List.of(assigneeId, reporterId, thirdId, fourthId), facilityId);

        var candidates = new EmployeeGateway().findOnDutyForFacility(connection, facilityId, now);
        assertEquals(List.of(assigneeId, reporterId, thirdId, fourthId),
                candidates.stream().map(Employee::getId).toList());
        candidates.forEach(employee -> assertEquals(Long.valueOf(teamId), employee.getWorkTeamId()));
        int seeded = count("select count(*) from Tickets");

        Ticket ticket = new Ticket();
        ticket.setFacilityId(facilityId);
        ticket.setType(TicketType.INSTALLATIONS);
        ticket.setDescription("The pool door is broken.");
        ticket.setAuthorId(authorId);
        Ticket opened = root.tickets.openTicket(ticket);
        assertEquals(TicketStatus.ASSIGNED, opened.getStatus());
        // None of these employees holds an unclosed ticket in the demo data, so the
        // tie between them goes to the first on duty, which is the lowest id.
        assertEquals(Long.valueOf(assigneeId), opened.getAssigneeId());

        Ticket duplicate = new Ticket();
        duplicate.setFacilityId(facilityId);
        duplicate.setType(TicketType.INSTALLATIONS);
        duplicate.setDescription("The same door needs repair.");
        duplicate.setAuthorId(reporterId);
        // Each employee reports in their own name.
        root.session.login(Principal.fromEmployee(
                new ips103.app.domain.entity.User(0, 1, 0, "user", ips103.app.domain.entity.User.Role.OPERATOR), reporterId));
        Ticket merged = root.tickets.openTicket(duplicate);
        assertEquals(opened.getId(), merged.getId());
        assertEquals(opened.getStatus(), merged.getStatus());
        assertEquals(opened.getCreatedAt(), merged.getCreatedAt());
        // The duplicate is merged into the one opened here: one ticket more than the demo seeds.
        assertEquals(seeded + 1, count("select count(*) from Tickets"));
        assertEquals(1, count("select count(*) from TicketReporters where ticketId = " + opened.getId()));
        assertEquals(1, count("select count(*) from TicketComments where ticketId = " + opened.getId()));
        assertEquals(0, count("select count(*) from pragma_foreign_key_check"));
    }

    @Test
    void resetsAPopulatedPreMergeSchema() throws Exception {
        // The PTO branch used the opposite foreign key between these two tables.
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("drop table Facilities");
            statement.executeUpdate("drop table WorkTeams");
            statement.executeUpdate("create table Facilities (id integer primary key, name text)");
            statement.executeUpdate(
                    "create table WorkTeams (id integer primary key, facilityId integer references Facilities(id), name text)");
            statement.executeUpdate("insert into Facilities values (1, 'Legacy facility')");
            statement.executeUpdate("insert into WorkTeams values (1, 1, 'Legacy team')");
        }

        database.createDatabase();
        database.loadData();

        assertEquals(4, count("select count(*) from Facilities"));
        assertEquals(0, count("select count(*) from WorkTeams"));
        assertEquals(0, count("select count(*) from pragma_foreign_key_check"));
    }

    /** Uses the demo schedules and real creation feature for assignments. */
    private long createTeam(CompositionRoot root, List<Long> employees, long facility) throws Exception {
        return root.workTeams.create(employees, List.of(facility)).id();
    }

    /** @return the map of rows of every table. */
    private Map<String, Integer> rows() {
        Map<String, Integer> rows = new LinkedHashMap<>();
        TABLES.forEach(table -> rows.put(table, count("select count(*) from " + table)));
        return rows;
    }

    /** @return the id of the employee whose person has the given email. */
    private long employeeIdOf(String email) {
        return count("select e.id from Employees e join People p on p.id = e.personId"
                + " where p.email = '" + email + "'");
    }

    private int count(String sql) {
        try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery(sql)) {
            result.next();
            return result.getInt(1);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot run " + sql, e);
        }
    }
}