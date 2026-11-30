package ips103.app.persistence.sql.impl.utils;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ips103.app.CompositionRoot;
import ips103.app.domain.entity.User;
import ips103.app.domain.value.PassCart;
import ips103.app.domain.value.PassPaymentMethod;
import ips103.app.persistence.sql.impl.SqlCommandExecutor;
import ips103.app.persistence.sql.impl.SqlMembers;
import ips103.app.persistence.sql.impl.SqlPasses;
import ips103.app.presentation.swing.booking.BookingViewModel;
import ips103.app.service.auth.session.Principal;

class PassDemoIntegrationTest {
    @TempDir Path temporary;

    @ParameterizedTest
    @ValueSource(booleans = {true,false})
    void demoEntitlementsAndHistoryWorkInEitherLoadOrderAndBookingCanReloadPurchasedUses(boolean initialFirst) throws Exception {
        String url = "jdbc:sqlite:" + temporary.resolve("demo.db");
        Database database = new Database() {
            @Override public Connection getConnection() {
                try {
                    var connection = DriverManager.getConnection(url);
                    try (var s = connection.createStatement()) { s.execute("PRAGMA foreign_keys=ON"); }
                    return connection;
                } catch (SQLException error) { throw new IllegalStateException(error); }
            }
        };
        database.createDatabase();
        if (initialFirst) { database.loadData(); database.loadDemo(); }
        else { database.loadDemo(); database.loadData(); }
        try (var connection = database.getConnection()) {
            try (var statement=connection.createStatement(); var rows=statement.executeQuery(
                    "select count(*) from BookingAttendees a join Bookings b on b.id=a.bookingId "
                    + "join Passes p on p.id=a.passId where p.facilityId<>b.facilityId or p.memberId<>a.memberId")) {
                assertTrue(rows.next()); assertEquals(0,rows.getInt(1));
            }
            var members = new SqlMembers(connection);
            var passes = new SqlPasses(connection);
            String[] categories = {"STANDARD","CHILD","SENIOR","STANDARD","CHILD"};
            for (int i=0; i<5; i++) {
                String email = "member" + (i+1) + "@example.com";
                var member = members.findAll().stream().filter(m -> m.getEmail().equals(email)).findFirst().orElseThrow();
                assertEquals(categories[i],member.getCategory().name());
                assertEquals(i>=3,member.isFamilyEligible());
                assertTrue(member.isActive());
            }
            var member2 = members.findAll().stream().filter(m -> m.getEmail().equals("member2@example.com")).findFirst().orElseThrow();
            assertTrue(passes.findAllOf(member2.getId()).stream().anyMatch(p -> p.getUsesLeft()==0 && p.getPaidCents()==null));
            assertTrue(passes.findAllOf(member2.getId()).stream().anyMatch(p -> Integer.valueOf(650).equals(p.getPaidCents()) && p.getPurchaseId()!=null));
            try (var s=connection.createStatement(); var rows=s.executeQuery(
                    "select count(*) from PassPurchases pp where pp.totalCents != (select sum(paidCents) from Passes p where p.purchaseId=pp.id)")) {
                assertTrue(rows.next()); assertEquals(0,rows.getInt(1));
            }
            var member4 = members.findAll().stream().filter(m -> m.getEmail().equals("member4@example.com")).findFirst().orElseThrow();
            var member3 = members.findAll().stream().filter(m -> m.getEmail().equals("member3@example.com")).findFirst().orElseThrow();
            assertEquals(0,passes.usesLeftOf(member3.getId()),"the last-use demo remains exhausted");
            assertTrue(passes.findAllOf(member4.getId()).isEmpty());
            var root = new CompositionRoot(new SqlCommandExecutor(database));
            root.session.login(Principal.fromMember(new User(1,1,member4.getPersonId(),"member4",User.Role.MEMBER),member4.getId()));
            var model = new BookingViewModel(member4.getId(),10);
            model.setData(root.bookings.listFacilities(),root.bookings.listMembers(),root.bookings.usesLeft(member4.getId()));
            assertEquals(0,model.usesLeft());
            var cart = new PassCart(List.of(new PassCart.Line(5,1)));
            root.passes.purchase(member4.getId(), 1L,cart,PassPaymentMethod.CARD,475,"new-demo-purchase");
            model.setData(root.bookings.listFacilities(),root.bookings.listMembers(),root.bookings.usesLeft(member4.getId()));
            assertEquals(5,model.usesLeft());
            assertEquals(5,root.bookings.listMembers().stream().filter(m -> m.memberId()==member4.getId()).findFirst().orElseThrow().usesLeft());
        }
    }
}
