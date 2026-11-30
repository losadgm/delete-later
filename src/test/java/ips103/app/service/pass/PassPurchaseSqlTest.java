package ips103.app.service.pass;

import ips103.app.domain.value.MemberCategory;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.User;
import ips103.app.domain.value.PassCart;
import ips103.app.domain.value.PassPaymentMethod;
import ips103.app.persistence.sql.impl.SqlCommandExecutor;
import ips103.app.persistence.sql.impl.SqlMembers;
import ips103.app.persistence.sql.impl.SqlUnitOfWork;
import ips103.app.persistence.sql.impl.utils.Database;
import ips103.app.service.auth.session.Principal;

class PassPurchaseSqlTest {
    private static final PassCart MIXED = new PassCart(List.of(new PassCart.Line(5, 1),
            new PassCart.Line(10, 1), new PassCart.Line(15, 1)));
    @TempDir Path temporary;
    private Database database;
    private CompositionRoot root;
    private long memberId;

    @BeforeEach
    void setup() throws Exception {
        String url = "jdbc:sqlite:" + temporary.resolve("purchase-service.db");
        database = new Database() {
            @Override public Connection getConnection() {
                try {
                    var connection = DriverManager.getConnection(url);
                    try (var statement = connection.createStatement()) { statement.execute("PRAGMA foreign_keys=ON"); }
                    return connection;
                } catch (SQLException error) { throw new IllegalStateException(error); }
            }
        };
        database.createDatabase();
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate("insert into Facilities(code,name,type) values ('gym','Gym','GYM')");
        }
        try (var connection = database.getConnection()) {
            memberId = new SqlMembers(connection).save(new Member(0,0,0,0,"12345678Z","Ana","Lopez",
                    "ana@example.com","Street 1","",true, MemberCategory.STANDARD, false)).getId();
        }
        root = signedInRoot();
    }

    @Test
    void mixedPurchaseSurvivesServiceRestartAndRetryDoesNotGrantMoreUses() throws Exception {
        var first = root.passes.purchase(memberId, 1L, MIXED, PassPaymentMethod.CASH, 2025, "persisted");
        assertEquals(30, first.totalUses());
        assertEquals(3, first.passIds().size());
        root = signedInRoot();
        assertEquals(first, root.passes.purchase(memberId, 1L, MIXED, PassPaymentMethod.CASH, 2025, "persisted"));
        var history = root.passes.myPasses(memberId);
        assertEquals(30, history.usesLeft());
        assertEquals(3, history.passes().size());
        assertEquals(List.of(975, 675, 375), history.passes().stream().map(p -> p.getPaidCents()).toList());
        try (var connection = database.getConnection()) {
            var work = new SqlUnitOfWork(connection);
            var header = work.forPassPurchases().findById(first.purchaseId()).orElseThrow();
            assertEquals(25, header.getVolumePercent());
            assertEquals(2700, header.getSubtotalCents());
            assertEquals(LocalDateTime.of(2026,11,23,10,0), header.getPurchasedAt());
        }
    }

    @Test
    void failureOnSecondPassRollsBackHeaderAndFirstPassAndAllowsSafeRetry() throws Exception {
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate("create trigger FailSecondPass before insert on Passes "
                    + "when (select count(*) from Passes where purchaseId=NEW.purchaseId) >= 1 "
                    + "begin select raise(abort,'simulated storage failure'); end");
        }
        assertThrows(ips103.app.persistence.exceptions.PersistenceException.class,
                () -> root.passes.purchase(memberId, 1L, MIXED, PassPaymentMethod.CARD, 2025, "retry"));
        assertEquals(0, root.passes.myPasses(memberId).usesLeft());
        assertTrue(root.passes.myPasses(memberId).passes().isEmpty());
        try (var connection = database.getConnection()) {
            assertTrue(new SqlUnitOfWork(connection).forPassPurchases().findByRequestToken(memberId, "retry").isEmpty());
            try (var statement = connection.createStatement()) { statement.executeUpdate("drop trigger FailSecondPass"); }
        }
        var result = root.passes.purchase(memberId, 1L, MIXED, PassPaymentMethod.CARD, 2025, "retry");
        assertEquals(30, result.totalUses());
        assertEquals(30, root.passes.myPasses(memberId).usesLeft());
    }

    @Test
    void storedEligibilityChangeIsRepricedAndConflictingRetryIsRejected() throws Exception {
        int displayed = root.passes.quote(memberId, 1L, MIXED).totalCents();
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate("update Members set category='SENIOR', familyEligible=1 where id=" + memberId);
        }
        var changed = assertThrows(QuoteChangedException.class,
                () -> root.passes.purchase(memberId, 1L, MIXED, PassPaymentMethod.CARD, displayed, "changed"));
        assertEquals(962, changed.currentQuote().totalCents());
        assertTrue(root.passes.myPasses(memberId).passes().isEmpty());
        root.passes.purchase(memberId, 1L, MIXED, PassPaymentMethod.CARD, 962, "changed");
        assertThrows(ips103.app.service.exceptions.BusinessException.class,
                () -> root.passes.purchase(memberId, 1L, MIXED, PassPaymentMethod.CASH, 962, "changed"));
        assertEquals(3, root.passes.myPasses(memberId).passes().size());
    }

    @Test
    void selectedFacilityAndRetryIdentitySurviveRestart() throws Exception {
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate("insert into Facilities(id,code,name,type) values (22,'pool','Pool','POOL')");
        }
        assertEquals(2, root.passes.listFacilities().size());
        var original = root.passes.purchase(memberId, 22L, MIXED, PassPaymentMethod.CARD, 2025, "pool-purchase");
        root = signedInRoot();
        assertEquals(original, root.passes.purchase(memberId, 22L, MIXED, PassPaymentMethod.CARD, 2025, "pool-purchase"));
        var error = assertThrows(ips103.app.service.exceptions.BusinessException.class,
                () -> root.passes.purchase(memberId, 1L, MIXED, PassPaymentMethod.CARD, 2025, "pool-purchase"));
        assertEquals("pass.request.conflict", error.validation().orElseThrow().errors().get(0).code());
        assertTrue(root.passes.myPasses(memberId).passes().stream().allMatch(pass -> pass.getFacilityId() == 22));
        var history = root.passes.myPasses(memberId);
        assertEquals("Pool",history.facilityNames().get(22L));
        assertEquals(30,history.usesLeftAt(22));
        assertEquals(0,history.usesLeftAt(1));
        assertEquals(30,root.bookings.usesLeft(memberId,22));
        assertEquals(0,root.bookings.usesLeft(memberId,1));
        var listed = root.bookings.listMembers().stream().filter(member -> member.memberId()==memberId).findFirst().orElseThrow();
        assertEquals(30,listed.usesLeftAt(22));
        assertEquals(0,listed.usesLeftAt(1));
        try (var connection = database.getConnection()) {
            var passes = new SqlUnitOfWork(connection).forPasses();
            assertEquals(30, passes.usesLeftOf(memberId, 22));
            assertEquals(0, passes.usesLeftOf(memberId, 1));
        }
    }

    @Test
    void facilityRemovedAfterQuoteIsRejectedBeforeAnyPurchaseWrites() throws Exception {
        int displayed = root.passes.quote(memberId, 1L, MIXED).totalCents();
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate("delete from Facilities where id=1");
        }
        assertTrue(root.passes.listFacilities().isEmpty());
        var error = assertThrows(ips103.app.service.exceptions.BusinessException.class,
                () -> root.passes.purchase(memberId, 1L, MIXED, PassPaymentMethod.CARD, displayed, "removed-facility"));
        assertEquals("pass.facility.notFound", error.validation().orElseThrow().errors().get(0).code());
        assertTrue(root.passes.myPasses(memberId).passes().isEmpty());
        try (var connection = database.getConnection()) {
            assertTrue(new SqlUnitOfWork(connection).forPassPurchases().findByRequestToken(memberId, "removed-facility").isEmpty());
        }
    }

    private CompositionRoot signedInRoot() {
        var composition = new CompositionRoot(new SqlCommandExecutor(database));
        composition.clock.set(LocalDateTime.of(2026,11,23,10,0), ZoneOffset.UTC);
        composition.session.login(Principal.fromMember(new User(1,1,0,"member",User.Role.MEMBER),memberId));
        return composition;
    }
}
