package ips103.app.service.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.entity.User;
import ips103.app.domain.value.EmployeeCriteria;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.user.UserService.UserSummary;
import ips103.app.service.user.impl.UserServiceImpl;

/**
 * Unit tests of the user use cases, run against an in-memory driven adapter (no
 * database).
 */
class UserServiceTest {
    private InMemoryUnitOfWork work;
    private UserServiceImpl service;

    @BeforeEach
    void setUp() {
        work = new InMemoryUnitOfWork();
        service = new UserServiceImpl(new InMemoryCommandExecutor(work));
    }

    @Test
    void listsAUserWithTheDataOfItsEmployee() throws BusinessException {
        Employee ada = work.forEmployees().save(employee("11111111H", "Ada", "Lovelace", "ada@example.com"));
        linkUser(ada, Role.ADMIN);

        List<UserSummary> found = service.findMore(new EmployeeCriteria(), Optional.empty(), 10);

        assertEquals(1, found.size());
        assertEquals("Ada", found.get(0).person().getName());
        assertEquals("Lovelace", found.get(0).person().getSurname());
        assertEquals("ada@example.com", found.get(0).person().getEmail());
        assertEquals(Role.ADMIN, found.get(0).user().getRole());
    }

    @Test
    void growsTheListFromTheCursor() throws BusinessException {
        saveEmployeesAndUsers();

        List<UserSummary> batch = service.findMore(new EmployeeCriteria(), Optional.empty(), 2);
        Optional<User> after = Optional.of(batch.get(batch.size() - 1).user());
        List<UserSummary> next = service.findMore(new EmployeeCriteria(), after, 2);

        assertEquals(List.of("Ada", "Grace"), names(batch));
        assertEquals(List.of("Linus"), names(next));
    }

    @Test
    void searchesTheUsersByTheDataOfTheirEmployee() throws BusinessException {
        saveEmployeesAndUsers();

        assertEquals(List.of("Grace"), names(service.findMore(byText("hopper"), Optional.empty(), 10)));
        assertEquals(1, service.findMore(byText("22222222J"), Optional.empty(), 10).size(),
                "the nif of the employee is searched too");
        assertEquals(List.of("Linus"), names(service.findMore(byText("s.torv"), Optional.empty(), 10)),
                "the username is searched too");
        assertTrue(service.findMore(byText("nobody"), Optional.empty(), 10).isEmpty());
    }

    @Test
    void listsTheAccountsOfMembersToo() throws BusinessException {
        saveEmployeesAndUsers();
        Member alan = work.forMembers().save(member("55555555K"));
        User account = newUser(Role.MEMBER);
        account.setPersonId(alan.getPersonId());
        account.setUsername("alan");
        work.forUsers().save(account);

        List<UserSummary> found = service.findMore(new EmployeeCriteria(), Optional.empty(), 10);

        assertEquals(List.of("Ada", "Grace", "Linus", "Alan"), names(found), "members sign in too");
        assertEquals("alan@example.com", found.get(3).person().getEmail());
    }

    @Test
    void rejectsAnAccountOfAPersonWhoIsNeitherEmployeeNorMember() {
        User account = newUser(Role.MEMBER);
        account.setPersonId(1000);
        account.setUsername("nobody");
        work.forUsers().save(account);

        assertThrows(BusinessException.class, () -> service.findMore(new EmployeeCriteria(), Optional.empty(), 10));
    }

    @Test
    void findsTheEmployeeOfAnOperatorAccount() throws BusinessException {
        Employee ada = work.forEmployees().save(employee("11111111H", "Ada", "Lovelace", "ada@example.com"));
        User user = linkUser(ada, Role.OPERATOR);

        Principal principal = service.principalOf(user);

        assertEquals(Optional.of(ada.getId()), principal.employeeId());
        assertTrue(principal.memberId().isEmpty());
        assertEquals(ada.getPersonId(), principal.getPersonId(), "the session belongs to the person of the account");
        assertTrue(principal.owns(Owner.fromPersonId(ada.getPersonId())), "the person owns what is theirs");
        assertFalse(principal.owns(Owner.fromPersonId(ada.getPersonId() + 1)));
    }

    @Test
    void findsBothRolesOfAnEmployeeWhoIsAlsoAMember() throws BusinessException {
        Employee ada = work.forEmployees().save(employee("11111111H", "Ada", "Lovelace", "ada@example.com"));
        Member member = work.forMembers().save(member("11111111H"));
        User user = linkUser(ada, Role.OPERATOR);

        Principal principal = service.principalOf(user);

        assertEquals(Optional.of(ada.getId()), principal.employeeId());
        assertEquals(Optional.of(member.getId()), principal.memberId(), "one sign in holds both roles");
    }

    @Test
    void findsTheMemberOfAMemberAccount() throws BusinessException {
        Member member = work.forMembers().save(member("55555555K"));
        User user = newUser(Role.MEMBER);
        user.setPersonId(member.getPersonId());
        user.setUsername("alan");
        work.forUsers().save(user);

        Principal principal = service.principalOf(user);

        assertEquals(Optional.of(member.getId()), principal.memberId());
        assertTrue(principal.employeeId().isEmpty());
    }

    @Test
    void rejectsAnAccountWhoseRoleDoesNotMatchItsPerson() {
        Member member = work.forMembers().save(member("55555555K"));
        User operator = newUser(Role.OPERATOR);
        operator.setPersonId(member.getPersonId());
        operator.setUsername("alan");
        work.forUsers().save(operator);
        Employee ada = work.forEmployees().save(employee("11111111H", "Ada", "Lovelace", "ada@example.com"));
        User employeeAsMember = linkUser(ada, Role.MEMBER);

        assertThrows(BusinessException.class, () -> service.principalOf(operator),
                "an operator account belongs to an employee");
        assertThrows(BusinessException.class, () -> service.principalOf(employeeAsMember),
                "a member account belongs to a member who is not an employee");
    }

    private void saveEmployeesAndUsers() {
        Employee ada = work.forEmployees().save(employee("11111111H", "Ada", "Lovelace", "ada@example.com"));
        Employee grace = work.forEmployees().save(employee("33333333P", "Grace", "Hopper", "grace@example.com"));
        Employee linus = work.forEmployees().save(employee("22222222J", "Linus", "Torvalds", "linus@example.com"));
        linkUser(ada, Role.OPERATOR);
        linkUser(grace, Role.OPERATOR);
        linkUser(linus, Role.ADMIN);
    }

    /**
     * Gives the person of the employee an account, as the scripts that load the
     * data do.
     */
    private User linkUser(Employee employee, Role role) {
        User user = newUser(role);
        user.setPersonId(employee.getPersonId());
        user.setUsername((employee.getName() + "." + employee.getSurname()).toLowerCase());
        return work.forUsers().save(user);
    }

    private static List<String> names(List<UserSummary> summaries) {
        return summaries.stream().map(summary -> summary.person().getName()).toList();
    }

    private static EmployeeCriteria byText(String text) {
        EmployeeCriteria criteria = new EmployeeCriteria();
        criteria.setText(text);
        return criteria;
    }

    private static Employee employee(String nif, String name, String surname, String email) {
        Employee employee = new Employee();
        employee.setNif(nif);
        employee.setName(name);
        employee.setSurname(surname);
        employee.setEmail(email);
        employee.setAddressLine1("Street 1");
        return employee;
    }

    private static Member member(String nif) {
        Member member = new Member();
        member.setNif(nif);
        member.setName("Alan");
        member.setSurname("Turing");
        member.setEmail("alan@example.com");
        member.setAddressLine1("Street 1");
        return member;
    }

    private static User newUser(Role role) {
        User user = new User();
        user.setRole(role);
        return user;
    }
}
