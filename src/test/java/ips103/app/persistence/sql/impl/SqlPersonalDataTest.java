package ips103.app.persistence.sql.impl;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.entity.Receipt;
import ips103.app.domain.entity.User;
import ips103.app.domain.value.Period;
import ips103.app.domain.value.PersonalDataRequestStatus;
import ips103.app.domain.value.PersonalDataRight;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.Database;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.personaldata.PersonalDataService.Correction;
import ips103.app.service.personaldata.PersonalDataService.PersonalData;
import ips103.app.service.personaldata.impl.command.CorrectMyData;
import ips103.app.service.personaldata.impl.command.FindPersonalData;
import ips103.app.service.personaldata.impl.command.RequestErasure;
import ips103.app.service.personaldata.impl.command.utils.Erasure;

/**
 * Integration tests of the data of a person read from the demo, every role and what
 * hangs from it, of their erasure and of the log of the rights exercised.
 */
class SqlPersonalDataTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 2, 9, 0);
    private static final Period NOVEMBER = new Period(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));

    private Database database;
    private Connection connection;

    @BeforeEach
    void loadTheDemo() {
        database = new Database();
        database.createDatabase();
        database.loadData();
        database.loadDemo();
        connection = database.getConnection();
    }

    @AfterEach
    void closeTheConnection() throws Exception {
        if (connection != null)
            connection.close();
    }

    @Test
    void readsEveryRoleOfAnEmployeeWhoIsAlsoAMember() throws Exception {
        PersonalData data = new FindPersonalData(personOf("employee1"), NOW).execute(new SqlUnitOfWork(connection));

        assertEquals("employee1", data.account().orElseThrow().username());
        assertTrue(data.employment().orElseThrow().active());
        assertFalse(data.employment().orElseThrow().schedule().isEmpty(), "the weekly schedule of the employee");
        assertTrue(data.membership().orElseThrow().active());
        assertTrue(data.membership().orElseThrow().number() > 0);
    }

    @Test
    void readsThePassesAndBookingsOfAMember() throws Exception {
        PersonalData data = new FindPersonalData(personOf("member1"), NOW).execute(new SqlUnitOfWork(connection));

        assertFalse(data.passes().isEmpty());
        assertFalse(data.bookings().isEmpty());
        assertTrue(data.bookings().stream().allMatch(booking -> !booking.facility().isEmpty()));
        assertTrue(data.employment().isEmpty());
    }

    @Test
    void recordsTheAccessWithoutAnyPersonalData() throws Exception {
        long person = personOf("member1");

        new FindPersonalData(person, NOW).execute(new SqlUnitOfWork(connection));

        List<PersonalDataRequest> requests = new SqlPersonalDataRequests(connection).findOfPerson(person);
        assertEquals(1, requests.size());
        assertEquals(PersonalDataRight.ACCESS, requests.get(0).getKind());
        assertEquals(person, requests.get(0).getActedBy());
        assertEquals(NOW, requests.get(0).getRequestedAt());
    }

    @Test
    void keepsWhatAPendingRequestAsksForUntilItIsResolved() throws Exception {
        long person = personOf("member1");
        long admin = personOf("admin1");
        SqlPersonalDataRequests requests = new SqlPersonalDataRequests(connection);
        PersonalDataRequest request = requests.save(
                PersonalDataRequest.pending(person, PersonalDataRight.CHANGE_NIF, person, NOW, "11111111H"));

        assertEquals(List.of(request), requests.findPending());
        PersonalDataRequest later = requests.save(PersonalDataRequest.done(person, PersonalDataRight.ACCESS, person,
                NOW.plusHours(1)));
        assertEquals(List.of(later, request), requests.findAll(), "every request, the latest first");

        request.resolve(PersonalDataRequestStatus.DONE, admin, NOW.plusDays(1));
        requests.update(request);

        PersonalDataRequest resolved = requests.findById(request.getId()).orElseThrow();
        assertEquals(PersonalDataRequestStatus.DONE, resolved.getStatus());
        assertEquals("", resolved.getDetail(), "the new NIF is not kept once applied");
        assertEquals(admin, resolved.getResolvedBy());
        assertEquals(NOW.plusDays(1), resolved.getResolvedAt());
        assertTrue(requests.findPending().isEmpty());
    }

    @Test
    void refusesToResolveARequestThatChangedSinceItWasRead() throws Exception {
        long person = personOf("member1");
        SqlPersonalDataRequests requests = new SqlPersonalDataRequests(connection);
        PersonalDataRequest request = requests.save(
                PersonalDataRequest.pending(person, PersonalDataRight.ERASE, person, NOW, ""));
        PersonalDataRequest stale = requests.findById(request.getId()).orElseThrow();
        request.resolve(PersonalDataRequestStatus.DONE, person, NOW);
        requests.update(request);

        stale.resolve(PersonalDataRequestStatus.REJECTED, person, NOW);

        assertThrows(PersistenceException.class, () -> requests.update(stale));
    }

    @Test
    void erasesAMemberWithoutBreakingWhatPointsAtThem() throws Exception {
        long person = personOf("member1");
        long member = new SqlMembers(connection).findByPersonId(person).orElseThrow().getId();
        Receipt receipt = new SqlReceipts(connection).save(new Receipt(0, 0, member, "Member One", "12345678Z",
                "Yoga", 3000, NOW.toLocalDate(), NOVEMBER.start(), NOVEMBER.end(), "Course fees 2026-11"));

        eraseThroughARequest(person, "member1");

        assertTrue(new SqlPeople(connection).findById(person).orElseThrow().isErased());
        assertTrue(new SqlUsers(connection).findByPersonId(person).isEmpty());
        assertFalse(new SqlMembers(connection).findById(member).orElseThrow().isActive());
        assertEquals(List.of(receipt), new SqlReceipts(connection).findOfMember(member),
                "the receipt keeps the payer it was issued to");
        PersonalDataRequest request = new SqlPersonalDataRequests(connection).findOfPerson(person).get(0);
        assertEquals(List.of(PersonalDataRight.ERASE, PersonalDataRequestStatus.DONE),
                List.of(request.getKind(), request.getStatus()));
    }

    @Test
    void correctsAPersonAndKeepsTheNifAskedForUntilTheAdministratorAppliesIt() throws Exception {
        long person = personOf("member1");
        Person stored = new SqlPeople(connection).findById(person).orElseThrow();

        new CorrectMyData(person, new Correction(stored.getVersion(), "87654321X", "Member", "One",
                "one@example.com", "Street 9", ""), NOW).execute(new SqlUnitOfWork(connection));

        Person corrected = new SqlPeople(connection).findById(person).orElseThrow();
        assertEquals(List.of("one@example.com", "Street 9", stored.getNif()),
                List.of(corrected.getEmail(), corrected.getAddressLine1(), corrected.getNif()));
        assertEquals("87654321X", new SqlPersonalDataRequests(connection).findPending().get(0).getDetail());
    }

    @Test
    void aMemberWhoLeftIsChargedOnlyUntilTheDayTheyLeft() throws Exception {
        Period december = new Period(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));
        long member = new SqlEnrollments(connection).findToPay(NOVEMBER).get(0).memberId();
        Member found = new SqlMembers(connection).findById(member).orElseThrow();
        assertTrue(chargedIn(december, member), "the course goes on in December");

        String confirmation = new SqlUsers(connection).findByPersonId(found.getPersonId())
                .map(User::getUsername).orElse(found.getNif());

        eraseThroughARequest(found.getPersonId(), confirmation);

        assertTrue(new SqlEnrollments(connection).findActiveOf(member).isEmpty(), "they left every course");
        assertTrue(chargedIn(NOVEMBER, member), "the days they were enrolled are still charged");
        assertFalse(chargedIn(december, member), "nothing after the day they left");
    }

    /** The person asks for their erasure, and the administrator carries it out. */
    private void eraseThroughARequest(long person, String confirmation) throws Exception {
        SqlUnitOfWork work = new SqlUnitOfWork(connection);
        PersonalDataRequest request = new RequestErasure(person, confirmation, NOW).execute(work);
        Erasure.of(work, person).apply(work, request, personOf("admin"), NOW);
    }

    private boolean chargedIn(Period period, long member) {
        return new SqlEnrollments(connection).findToPay(period).stream().anyMatch(course -> course.memberId() == member);
    }

    @Test
    void theLogCanBeAddedToADatabaseMoreThanOnce() {
        assertDoesNotThrow(() -> database.loadScript("/migrations/007-personal-data-requests.sql"));
    }

    private long personOf(String username) throws SQLException, BusinessException {
        try (var statement = connection.prepareStatement("select personId from Users where username = ?")) {
            statement.setString(1, username);
            try (var rows = statement.executeQuery()) {
                if (!rows.next())
                    throw new BusinessException("There is no user " + username);
                return rows.getLong(1);
            }
        }
    }
}
