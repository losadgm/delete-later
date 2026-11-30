package ips103.app.service.auth.owner;

/**
 * Subject that owns the data an operation works with.
 */
public sealed interface Owner permits EmployeeOwner, MemberOwner, PersonOwner {

    /** @return id of the subject. */
    long id();

    /**
     * Creates the owner of an employee.
     *
     * @param employeeId employee id.
     * @return the owner of the employee.
     */
    static Owner fromEmployeeId(long employeeId) {
        return new EmployeeOwner(employeeId);
    }

    /**
     * Creates the owner of a member.
     *
     * @param memberId member id.
     * @return the owner of the member.
     */
    static Owner fromMemberId(long memberId) {
        return new MemberOwner(memberId);
    }

    /**
     * Creates the owner of a person: what is theirs whatever roles they hold, such
     * as their personal data.
     *
     * @param personId person id.
     * @return the owner of the person.
     */
    static Owner fromPersonId(long personId) {
        return new PersonOwner(personId);
    }
}
