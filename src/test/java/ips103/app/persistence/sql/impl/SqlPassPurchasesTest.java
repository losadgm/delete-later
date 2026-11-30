package ips103.app.persistence.sql.impl;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Pass;
import ips103.app.domain.entity.PassPurchase;
import ips103.app.domain.value.MemberCategory;
import ips103.app.domain.value.PassPaymentMethod;
import ips103.app.persistence.sql.impl.utils.Database;

class SqlPassPurchasesTest {
    @TempDir Path temporary;
    private Database database;
    private long memberId;

    @BeforeEach
    void createDatabase() throws Exception {
        String url = "jdbc:sqlite:" + temporary.resolve("purchases.db");
        database = new Database() {
            @Override public Connection getConnection() {
                try {
                    Connection connection = DriverManager.getConnection(url);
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
            memberId = new SqlMembers(connection).save(member()).getId();
        }
    }

    @ParameterizedTest
    @EnumSource(MemberCategory.class)
    void roundTripsTrustedEligibilityThroughEveryMemberQuery(MemberCategory category) throws Exception {
        try (var connection = database.getConnection()) {
            var repository = new SqlMembers(connection);
            Member member = member();
            member.setNif("11111111H");
            member.setEmail("second@example.com");
            member.setCategory(category);
            member.setFamilyEligible(true);
            repository.save(member);
            List<Member> found = List.of(repository.findById(member.getId()).orElseThrow(),
                    repository.findByPersonId(member.getPersonId()).orElseThrow(),
                    repository.findAll().stream().filter(m -> m.getId() == member.getId()).findFirst().orElseThrow());
            for (Member actual : found) {
                assertEquals(category, actual.getCategory());
                assertTrue(actual.isFamilyEligible());
                assertEquals(member.person(), actual.person());
            }
            assertEquals(MemberCategory.STANDARD, repository.findById(memberId).orElseThrow().getCategory());
            assertFalse(repository.findById(memberId).orElseThrow().isFamilyEligible());
        }
    }

    @ParameterizedTest
    @EnumSource(PassPaymentMethod.class)
    void purchaseAndAllocatedPricesSurviveConnectionClose(PassPaymentMethod method) throws Exception {
        PassPurchase purchase = purchase(memberId, "request");
        purchase.setPaymentMethod(method);
        Pass first;
        Pass second;
        try (var connection = database.getConnection()) {
            var work = new SqlUnitOfWork(connection);
            connection.setAutoCommit(false);
            work.forPassPurchases().save(purchase);
            first = work.forPasses().save(pass(memberId, 10, 0, purchase.getId(), 342));
            second = work.forPasses().save(pass(memberId, 10, 10, purchase.getId(), 342));
            connection.commit();
        }
        try (var connection = database.getConnection()) {
            var work = new SqlUnitOfWork(connection);
            assertEquals(purchase, work.forPassPurchases().findById(purchase.getId()).orElseThrow());
            assertEquals(purchase, work.forPassPurchases().findByRequestToken(memberId, "request").orElseThrow());
            assertTrue(work.forPassPurchases().findByRequestToken(memberId + 1, "request").isEmpty());
            assertEquals(List.of(second, first), work.forPasses().findAllOf(memberId));
            assertEquals(684, work.forPasses().findAllOf(memberId).stream().mapToInt(Pass::getPaidCents).sum());
            assertEquals(0, work.forPasses().findById(first.getId()).orElseThrow().getUsesLeft());
            second.spendUse();
            work.forPasses().update(second);
            assertEquals(second, work.forPasses().findById(second.getId()).orElseThrow());
        }
    }

    @Test
    void historyIncludesLegacyAndExhaustedPassesWhileConsumptionStaysFifo() throws Exception {
        try (var connection = database.getConnection()) {
            var passes = new SqlPasses(connection);
            Pass older = pass(memberId, 5, 2, null, null);
            older.setPurchasedOn(LocalDate.of(2020, 1, 1));
            passes.save(older);
            Pass first = passes.save(pass(memberId, 5, 5, null, null));
            Pass second = passes.save(pass(memberId, 15, 0, null, null));
            Pass third = passes.save(pass(memberId, 10, 10, null, null));
            assertEquals(List.of(third, second, first, older), passes.findAllOf(memberId));
            assertEquals(List.of(older, first, third), passes.findWithUsesOf(memberId));
            assertEquals(17, passes.usesLeftOf(memberId));
            assertNull(passes.findById(second.getId()).orElseThrow().getPaidCents());
            assertTrue(passes.findAllOf(memberId + 1).isEmpty());
        }
    }

    @Test
    void failedTransactionLeavesNeitherHeaderNorPasses() throws Exception {
        var executor = new SqlCommandExecutor(database);
        assertThrows(IllegalStateException.class, () -> executor.execute(work -> {
            PassPurchase purchase = work.forPassPurchases().save(purchase(memberId, "rollback"));
            work.forPasses().save(pass(memberId, 10, 10, purchase.getId(), 342));
            throw new IllegalStateException("simulated failure after first bundle");
        }));
        try (var connection = database.getConnection()) {
            var work = new SqlUnitOfWork(connection);
            assertTrue(work.forPassPurchases().findByRequestToken(memberId, "rollback").isEmpty());
            assertTrue(work.forPasses().findAllOf(memberId).isEmpty());
        }
    }

    @Test
    void requestTokensAreUniquePerMemberAndBadStorageValuesAreRejected() throws Exception {
        try (var connection = database.getConnection()) {
            var purchases = new SqlPassPurchases(connection);
            purchases.save(purchase(memberId, "same"));
            assertThrows(SQLException.class, () -> purchases.save(purchase(memberId, "same")));
            Member other = member();
            other.setNif("11111111H");
            other.setEmail("other@example.com");
            long otherId = new SqlMembers(connection).save(other).getId();
            assertDoesNotThrow(() -> purchases.save(purchase(otherId, "same")));
            try (var statement = connection.createStatement()) {
                for (String assignment : List.of("totalCents=-1", "subtotalCents=1.5", "volumePercent=21",
                        "memberPercent=25", "familyPercent=10", "paymentMethod='REAL'", "requestToken=' '", "memberId=99999")) {
                    assertThrows(SQLException.class, () -> statement.executeUpdate("UPDATE PassPurchases SET " + assignment));
                }
                assertThrows(SQLException.class, () -> statement.executeUpdate("UPDATE Members SET category='UNKNOWN'"));
                assertThrows(SQLException.class, () -> statement.executeUpdate("UPDATE Members SET familyEligible=2"));
                assertThrows(SQLException.class, () -> new SqlPasses(connection).save(pass(memberId, 5, 5, 99999L, 500)));
                assertThrows(SQLException.class, () -> new SqlPasses(connection).save(pass(memberId, 5, 5, null, -1)));
            }
        }
    }

    private static Member member() {
        return new Member(0, 0, 0, 0, "12345678Z", "Ana", "Lopez", "ana@example.com", "Street 1", "", true, MemberCategory.STANDARD, false);
    }

    @Test
    void facilityQueriesIsolateBalancesAndPreserveFifoOrder() throws Exception {
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate("insert into Facilities(code,name,type) values ('pool','Pool','POOL')");
            var passes = new SqlPasses(connection);
            Pass old = pass(memberId, 5, 2, null, null);
            old.setPurchasedOn(LocalDate.of(2020, 1, 1));
            passes.save(old);
            Pass first = passes.save(pass(memberId, 5, 5, null, null));
            Pass second = passes.save(pass(memberId, 10, 10, null, null));
            Pass exhausted = passes.save(pass(memberId, 5, 0, null, null));
            Pass pool = pass(memberId, 15, 15, null, null);
            pool.setFacilityId(2);
            passes.save(pool);

            assertEquals(pool, passes.findById(pool.getId()).orElseThrow());
            assertTrue(passes.findAllOf(memberId).contains(exhausted));
            assertEquals(List.of(old, first, second), passes.findWithUsesOf(memberId, 1));
            assertEquals(List.of(pool), passes.findWithUsesOf(memberId, 2));
            assertEquals(17, passes.usesLeftOf(memberId, 1));
            assertEquals(15, passes.usesLeftOf(memberId, 2));
            assertEquals(32, passes.usesLeftOf(memberId));
            assertEquals(0, passes.usesLeftOf(memberId + 1, 2));
            assertTrue(passes.findWithUsesOf(memberId, 999).isEmpty());
            pool.spendUse();
            passes.update(pool);
            assertEquals(14, passes.usesLeftOf(memberId, 2));
            assertEquals(2, passes.findById(pool.getId()).orElseThrow().getFacilityId());
        }
    }

    @Test
    void facilityIsRequiredAndMustExist() throws Exception {
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            var passes = new SqlPasses(connection);
            Pass invalid = pass(memberId, 5, 5, null, null);
            invalid.setFacilityId(999);
            assertThrows(SQLException.class, () -> passes.save(invalid));
            assertThrows(SQLException.class, () -> statement.executeUpdate(
                    "insert into Passes(memberId,usesBought,usesLeft,purchasedOn) values (" + memberId + ",5,5,'2026-11-23')"));
        }
    }

    private static Pass pass(long member, int size, int left, Long purchase, Integer paid) {
        return new Pass(0, 0, member, size, left, LocalDate.of(2026, 11, 22), purchase, paid, 1L);
    }

    private static PassPurchase purchase(long memberId, String token) {
        return new PassPurchase(0, memberId, LocalDateTime.of(2026, 11, 22, 10, 30, 15),
                1800, 20, 50, 5, 684, PassPaymentMethod.CARD, token);
    }
}
