package ips103.app.persistence.sql.impl;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Person;
import ips103.app.persistence.Members;
import ips103.app.persistence.sql.impl.gateway.MemberGateway;
import ips103.app.persistence.sql.impl.gateway.PersonGateway;

/**
 * SQL implementation of the {@link Members} port: it delegates to the gateways
 * of the members and of their people, within the transaction of its connection.
 */
public final class SqlMembers implements Members {
    private final Connection connection;
    private final MemberGateway members = new MemberGateway();
    private final PersonGateway people = new PersonGateway();

    /**
     * Creates the repository over the connection of a transaction.
     *
     * @param connection open transaction connection.
     */
    public SqlMembers(Connection connection) {
        assert connection != null : "connection cannot be null";
        this.connection = connection;
    }

    /** {@inheritDoc} */
    @Override
    public Member save(Member member) {
        Person person = member.person();
        people.save(connection, person);
        member.setPersonId(person.getId());
        member.setPersonVersion(person.getVersion());
        members.insert(connection, member);
        return member;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Member> findById(long id) {
        return members.findById(connection, id);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Member> findByPersonId(long personId) {
        return members.findByPersonId(connection, personId);
    }

    /** {@inheritDoc} */
    @Override
    public List<Member> findAll() {
        return members.findAll(connection);
    }

    /** {@inheritDoc} */
    @Override
    public void deactivate(Member member) {
        members.deactivate(connection, member);
    }
}
