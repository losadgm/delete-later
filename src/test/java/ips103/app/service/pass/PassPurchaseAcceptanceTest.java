package ips103.app.service.pass;

import ips103.app.domain.value.MemberCategory;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Path;
import java.sql.*;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import ips103.app.CompositionRoot;
import ips103.app.DemoScenario;
import ips103.app.domain.entity.*;
import ips103.app.domain.value.*;
import ips103.app.domain.validation.booking.Stretch;
import ips103.app.persistence.sql.impl.*;
import ips103.app.persistence.sql.impl.utils.Database;
import ips103.app.service.auth.session.Principal;

/** Cross-layer acceptance using real SQLite transactions and public guarded services. */
class PassPurchaseAcceptanceTest {
    @TempDir Path temporary;
    Database database;
    CompositionRoot root;
    long memberId;

    @BeforeEach void setup() throws Exception {
        String url = "jdbc:sqlite:" + temporary.resolve("acceptance.db");
        database = new Database() {
            @Override public Connection getConnection() {
                try {
                    var connection = DriverManager.getConnection(url);
                    try (var s=connection.createStatement()) { s.execute("PRAGMA foreign_keys=ON"); }
                    return connection;
                } catch (SQLException error) { throw new IllegalStateException(error); }
            }
        };
        database.createDatabase(); database.loadData();
        try (var connection=database.getConnection()) {
            memberId=new SqlMembers(connection).save(new Member(0,0,0,0,"12345678Z","Acceptance","Member",
                    "acceptance@example.com","Street 1","",true, MemberCategory.STANDARD, false)).getId();
        }
        root=new CompositionRoot(new SqlCommandExecutor(database));
        root.clock.set(LocalDateTime.of(2026,11,23,9,0),ZoneOffset.UTC);
        signIn(memberId);
    }
    @ParameterizedTest @MethodSource("matrix")
    void persistsConfirmedPricingMatrix(int five, int ten, int fifteen, MemberCategory category, boolean family, int expected) throws Exception {
        try (var connection=database.getConnection(); var update=connection.prepareStatement("update Members set category=?,familyEligible=? where id=?")) {
            update.setString(1,category.name()); update.setBoolean(2,family); update.setLong(3,memberId); update.executeUpdate();
        }
        var cart=new PassCart(List.of(new PassCart.Line(5,five),new PassCart.Line(10,ten),new PassCart.Line(15,fifteen)));
        assertEquals(expected,root.passes.quote(memberId, 1L,cart).totalCents());
        var result=root.passes.purchase(memberId, 1L,cart,PassPaymentMethod.CARD,expected,"matrix");
        assertEquals(five+ten+fifteen,result.passIds().size());
        assertEquals(5*five+10*ten+15*fifteen,result.totalUses());
        var restarted=new CompositionRoot(new SqlCommandExecutor(database));
        restarted.session.login(Principal.fromMember(new User(1,1,0,"acceptance",User.Role.MEMBER),memberId));
        var history=restarted.passes.myPasses(memberId);
        assertEquals(expected,history.passes().stream().mapToInt(Pass::getPaidCents).sum());
        assertEquals(result.totalUses(),history.usesLeft());
        assertTrue(history.passes().stream().allMatch(p -> p.getUsesBought()==p.getUsesLeft()));
    }
    static Stream<Arguments> matrix() {
        var standard=MemberCategory.STANDARD;
        return Stream.of(
                Arguments.of(1,0,0,standard,false,500),Arguments.of(0,1,0,standard,false,900),Arguments.of(0,0,1,standard,false,1300),
                Arguments.of(2,0,0,standard,false,800),Arguments.of(3,0,0,standard,false,1125),Arguments.of(4,0,0,standard,false,1400),
                Arguments.of(5,0,0,standard,false,1750),Arguments.of(1,1,0,standard,false,1120),Arguments.of(1,1,1,standard,false,2025),
                Arguments.of(1,1,2,standard,false,2800),Arguments.of(1,2,2,standard,false,3430),Arguments.of(1,0,0,standard,true,475),
                Arguments.of(0,0,1,MemberCategory.CHILD,false,650),Arguments.of(0,0,1,MemberCategory.SENIOR,false,650),
                Arguments.of(0,2,0,MemberCategory.CHILD,true,684),Arguments.of(0,2,0,MemberCategory.SENIOR,true,684),
                Arguments.of(0,0,3,MemberCategory.CHILD,true,1389),Arguments.of(0,0,3,MemberCategory.SENIOR,true,1389),
                Arguments.of(0,0,4,MemberCategory.CHILD,true,1729),Arguments.of(0,0,4,MemberCategory.SENIOR,true,1729));
    }
    @Test void fullLegacyDatabaseUpgradePreservesPassesAndBookingReferencesAcrossRepeatedStartup() throws Exception {
        for (String script:DemoScenario.STAFFED.scripts()) database.loadScript(script);
        String beforePasses;
        String beforeAttendees;
        try (var connection=database.getConnection(); var s=connection.createStatement()) {
            // Construct a disposable full pre-feature schema without altering its pass/booking data.
            s.executeUpdate("drop index PassesByMemberFacility");
            s.executeUpdate("alter table Passes drop column facilityId");
            s.executeUpdate("alter table Passes drop column purchaseId");
            s.executeUpdate("alter table Passes drop column paidCents");
            s.executeUpdate("drop table PassPurchases");
            s.executeUpdate("alter table Members drop column category");
            s.executeUpdate("alter table Members drop column familyEligible");
            beforePasses=rows(connection,"select id,version,memberId,usesBought,usesLeft,purchasedOn from Passes order by id");
            beforeAttendees=rows(connection,"select id,bookingId,memberId,passId from BookingAttendees order by id");
        }
        database.upgradePassPurchases();
        database.upgradePassFacilities();
        database.upgradePassPurchases();
        database.upgradePassFacilities();
        try (var connection=database.getConnection(); var s=connection.createStatement()) {
            assertEquals(beforePasses,rows(connection,"select id,version,memberId,usesBought,usesLeft,purchasedOn from Passes order by id"));
            assertEquals(beforeAttendees,rows(connection,"select id,bookingId,memberId,passId from BookingAttendees order by id"));
            try (var result=s.executeQuery("select count(*) from Passes where purchaseId is not null or paidCents is not null")) {
                assertTrue(result.next()); assertEquals(0,result.getInt(1));
            }
            assertEquals(MemberCategory.STANDARD,new SqlMembers(connection).findById(memberId).orElseThrow().getCategory());
            assertFalse(s.executeQuery("PRAGMA foreign_key_check").next());
            try (var result=s.executeQuery("select count(*) from Passes where facilityId is null or facilityId not in (select id from Facilities)")) {
                assertTrue(result.next()); assertEquals(0,result.getInt(1));
            }
        }
    }
    private static String rows(Connection connection,String query) throws SQLException {
        var output=new StringBuilder();
        try (var s=connection.createStatement(); var rows=s.executeQuery(query)) {
            while(rows.next()) {
                for(int i=1;i<=rows.getMetaData().getColumnCount();i++) output.append(rows.getString(i)).append('|');
                output.append('\n');
            }
        }
        return output.toString();
    }
    @Test void newPassesNeverExpireAndBookingsUseOldestThenIdOneUsePerAttendeeRegardlessOfHours() throws Exception {
        for (String script:DemoScenario.STAFFED.scripts()) database.loadScript(script);
        long facility=root.bookings.listFacilities().get(0).getId();
        long other;
        long legacy;
        try (var connection=database.getConnection()) {
            // The generic demo fallback also gives this synthetic member a pass.
            try (var remove=connection.prepareStatement("delete from Passes where memberId=?")) {
                remove.setLong(1,memberId); remove.executeUpdate();
            }
            other=new SqlMembers(connection).save(new Member(0,0,0,0,"11111111H","Other","Member","other-acceptance@example.com","Street 1","",true, MemberCategory.STANDARD, false)).getId();
            legacy=new SqlPasses(connection).save(new Pass(0,0,memberId,5,1,LocalDate.of(2010,1,1), null, null, facility)).getId();
        }
        var cart=new PassCart(List.of(new PassCart.Line(5,2)));
        var bought=root.passes.purchase(memberId, facility,cart,PassPaymentMethod.CASH,800,"fifo");
        signIn(other);
        var others=root.passes.purchase(other, facility,new PassCart(List.of(new PassCart.Line(10,1))),PassPaymentMethod.CARD,900,"other");
        signIn(memberId);
        LocalDate monday=LocalDate.of(2046,1,1).with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
        root.clock.set(monday.minusDays(1).atTime(7,0),ZoneOffset.UTC);
        var first=root.bookings.book(memberId,facility,BookingKind.GROUP,
                List.of(new Stretch(monday.atTime(10,0),monday.atTime(12,0))),List.of(memberId,other));
        assertEquals(legacy,first.getAttendees().stream().filter(a -> a.getMemberId()==memberId).findFirst().orElseThrow().getPassId());
        assertEquals(others.passIds().get(0),first.getAttendees().stream().filter(a -> a.getMemberId()==other).findFirst().orElseThrow().getPassId());
        assertEquals(10,root.passes.myPasses(memberId).usesLeft());
        try (var connection=database.getConnection()) {
            assertEquals(9,new SqlPasses(connection).usesLeftOf(other));
        }
        var second=root.bookings.book(memberId,facility,BookingKind.INDIVIDUAL,
                List.of(new Stretch(monday.plusDays(1).atTime(10,0),monday.plusDays(1).atTime(12,0))),List.of(memberId));
        assertEquals(bought.passIds().get(0),second.getAttendees().get(0).getPassId());
        for (int day=2;day<=5;day++) {
            root.clock.set(monday.plusDays(day-1).atTime(7,0),ZoneOffset.UTC);
            root.bookings.book(memberId,facility,BookingKind.INDIVIDUAL,
                    List.of(new Stretch(monday.plusDays(day).atTime(10,0),monday.plusDays(day).atTime(12,0))),List.of(memberId));
        }
        root.clock.set(monday.plusWeeks(1).minusDays(1).atTime(7,0),ZoneOffset.UTC);
        var next=root.bookings.book(memberId,facility,BookingKind.INDIVIDUAL,
                List.of(new Stretch(monday.plusWeeks(1).atTime(10,0),monday.plusWeeks(1).atTime(12,0))),List.of(memberId));
        assertEquals(bought.passIds().get(1),next.getAttendees().get(0).getPassId());
        assertEquals(4,root.passes.myPasses(memberId).usesLeft());
    }
    @Test
    void facilityBookingRejectsWrongPassesRollsBackPartialChargesAndRefundsOriginalPasses() throws Exception {
        long other;
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate("insert into WorkTeams(name) values ('Booking test team')");
            statement.executeUpdate("update Facilities set workTeamId=(select id from WorkTeams where name='Booking test team')");
            other = new SqlMembers(connection).save(new Member(0,0,0,0,"11111111H","Other","Member",
                    "other@example.com","Street 1","",true,MemberCategory.STANDARD,false)).getId();
        }
        var facilities = root.passes.listFacilities();
        long pool = facilities.stream().filter(facility -> facility.getCode().equals("swimming-pool")).findFirst().orElseThrow().getId();
        long gym = facilities.stream().filter(facility -> facility.getCode().equals("gym")).findFirst().orElseThrow().getId();
        var cart = new PassCart(List.of(new PassCart.Line(5,1)));
        var own = root.passes.purchase(memberId,pool,cart,PassPaymentMethod.CARD,500,"pool");
        signIn(other);
        var wrong = root.passes.purchase(other,gym,cart,PassPaymentMethod.CARD,500,"gym");
        signIn(memberId);
        var slots = List.of(new Stretch(LocalDateTime.of(2026,11,24,10,0),LocalDateTime.of(2026,11,24,12,0)));
        var error = assertThrows(ips103.app.service.exceptions.BusinessException.class,
                () -> root.bookings.book(memberId,pool,BookingKind.GROUP,slots,List.of(memberId,other)));
        assertTrue(error.validation().orElseThrow().errors().stream().anyMatch(rule ->
                rule.property().equals("attendees[1]") && rule.code().equals("booking.attendee.noUses")));
        var day = root.bookings.availability(memberId,slots.get(0).start().toLocalDate(),BookingKind.GROUP,List.of(other))
                .stream().filter(found -> found.facility().getId()==pool).findFirst().orElseThrow();
        assertFalse(day.isBookable(slots));
        assertTrue(root.bookings.myBookings(memberId).isEmpty());

        signIn(other);
        var matching = root.passes.purchase(other,pool,cart,PassPaymentMethod.CARD,500,"pool");
        signIn(memberId);
        List<Pass> before;
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            var passes = new SqlPasses(connection);
            before = List.of(passes.findById(own.passIds().get(0)).orElseThrow(),
                    passes.findById(matching.passIds().get(0)).orElseThrow());
            statement.executeUpdate("create trigger FailLaterAttendee before update of usesLeft on Passes "
                    + "when OLD.memberId=" + other + " and NEW.usesLeft < OLD.usesLeft "
                    + "begin select raise(abort,'simulated later attendee failure'); end");
        }
        assertThrows(ips103.app.persistence.exceptions.PersistenceException.class,
                () -> root.bookings.book(memberId,pool,BookingKind.GROUP,slots,List.of(memberId,other)));
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            var passes = new SqlPasses(connection);
            for (Pass pass : before) assertEquals(pass, passes.findById(pass.getId()).orElseThrow());
            statement.executeUpdate("drop trigger FailLaterAttendee");
        }
        assertTrue(root.bookings.myBookings(memberId).isEmpty());
        var booked = root.bookings.book(memberId,pool,BookingKind.GROUP,slots,List.of(memberId,other));
        assertEquals(List.of(own.passIds().get(0),matching.passIds().get(0)),
                booked.getAttendees().stream().map(BookingAttendee::getPassId).toList());
        // Change permissions remain disabled; exercise their transaction directly for future use.
        var changes = new ips103.app.service.booking.change.impl.BookingChangeServiceImpl(new SqlCommandExecutor(database),root.clock);
        changes.cancel(memberId,booked.getId(),booked.getVersion());
        try (var connection = database.getConnection()) {
            var passes = new SqlPasses(connection);
            assertEquals(5,passes.usesLeftOf(memberId,pool));
            assertEquals(5,passes.usesLeftOf(other,pool));
            assertEquals(5,passes.findById(wrong.passIds().get(0)).orElseThrow().getUsesLeft());
        }
    }

    private void signIn(long id) { root.session.login(Principal.fromMember(new User(id,1,0,"acceptance",User.Role.MEMBER),id)); }
}
