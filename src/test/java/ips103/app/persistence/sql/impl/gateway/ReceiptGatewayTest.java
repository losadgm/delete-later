package ips103.app.persistence.sql.impl.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.Receipt;
import ips103.app.domain.value.Period;
import ips103.app.persistence.sql.impl.SqlMembers;
import ips103.app.persistence.sql.impl.utils.Database;

/** Integration tests of the receipts against the database. */
class ReceiptGatewayTest {
    private static final Period NOVEMBER = new Period(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));

    private Connection connection;
    private final ReceiptGateway receipts = new ReceiptGateway();

    @BeforeEach
    void createTheDatabase() {
        Database database = new Database();
        database.createDatabase();
        database.loadData();
        connection = database.getConnection();
    }

    @AfterEach
    void closeTheConnection() throws Exception {
        if (connection != null)
            connection.close();
    }

    @Test
    void keepsThePayerAsItWasWhenTheReceiptWasIssued() {
        Member member = new SqlMembers(connection).save(member());
        receipts.insert(connection, receipt(member));

        Person renamed = member.person();
        renamed.setName("Ada");
        renamed.setNif("11111111H");
        new PersonGateway().update(connection, renamed);

        List<Receipt> found = receipts.findWithin(connection, NOVEMBER);
        assertEquals(1, found.size());
        assertEquals("Grace Hopper", found.get(0).getMemberName(), "a receipt keeps the name it was issued to");
        assertEquals("12345678Z", found.get(0).getMemberNif());
        assertEquals(found, receipts.findOfMember(connection, member.getId()), "the member reads the same receipt");
    }

    private static Receipt receipt(Member member) {
        return new Receipt(0, 0, member.getId(), "Grace Hopper", "12345678Z", "Yoga", 3000,
                LocalDate.of(2026, 11, 1), NOVEMBER.start(), NOVEMBER.end(), "Course fees 2026-11");
    }

    private static Member member() {
        Member member = new Member();
        member.setNif("12345678Z");
        member.setName("Grace");
        member.setSurname("Hopper");
        member.setEmail("grace@example.com");
        member.setAddressLine1("Street 1");
        return member;
    }
}
