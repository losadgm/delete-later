package ips103.app.persistence;

import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Member;

/**
 * Access to the members of the facilities.
 */
public interface Members {

    /**
     * Saves a new member. The person is identified by the nif: a person who
     * already exists, for instance an employee, becomes a member with the given
     * personal data, and anyone else is saved as a new person.
     *
     * @param member member to save; the assigned ids and versions of the member
     *               and of its person are set on it.
     * @return the saved member.
     */
    Member save(Member member);

    /**
     * Returns the member with the given id.
     *
     * @param id member id.
     * @return the member, or {@code Optional.empty()} if there is none with that
     *         id.
     */
    Optional<Member> findById(long id);

    /**
     * Returns the membership of a person.
     *
     * @param personId id of the person.
     * @return the member, or {@code Optional.empty()} if the person is not a
     *         member.
     */
    Optional<Member> findByPersonId(long personId);

    /**
     * Returns every member, by surname and name.
     *
     * @return the members.
     */
    List<Member> findAll();

    /**
     * Ends the membership of a member: they can no longer book, attend or be
     * charged, and their history stays.
     *
     * @param member member to end, identified by id and version; the new state and
     *               version are assigned to it.
     */
    void deactivate(Member member);
}
