package ips103.app.persistence.memory;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Person;
import ips103.app.persistence.Members;
import ips103.app.service.exceptions.UnexpectedException;

/**
 * In-memory implementation of the {@link Members} port, for running the
 * application without a database.
 */
public final class InMemoryMembers implements Members {
    private static final int INITIAL_VERSION = 1;

    private final InMemoryPeople people;
    /** The membership of each member: its personal data are read from its person. */
    private final Map<Long, Member> byId = new LinkedHashMap<>();
    private long nextId = 1;

    /**
     * Creates the repository reading the personal data from the people.
     *
     * @param people store of the people.
     */
    InMemoryMembers(InMemoryPeople people) {
        this.people = people;
    }

    /** {@inheritDoc} */
    @Override
    public Member save(Member member) {
        Person person = member.person();
        people.save(person);
        member.setPersonId(person.getId());
        member.setPersonVersion(person.getVersion());
        member.setId(nextId++);
        member.setVersion(INITIAL_VERSION);
        member.setActive(true);
        byId.put(member.getId(), copyOf(member));
        return member;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Member> findById(long id) {
        return Optional.ofNullable(byId.get(id)).map(this::read);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Member> findByPersonId(long personId) {
        return byId.values().stream().filter(member -> member.getPersonId() == personId).map(this::read)
                .findFirst();
    }

    /** {@inheritDoc} */
    @Override
    public List<Member> findAll() {
        return byId.values().stream().map(this::read)
                .sorted(Comparator.comparing(Member::getSurname).thenComparing(Member::getName)
                        .thenComparingLong(Member::getId))
                .toList();
    }

    /**
     * Ends the membership of a member, for the tests: there is no use case for it
     * yet.
     *
     * @param id id of the member.
     */
    public void deactivate(long id) {
        byId.get(id).setActive(false);
    }

    /** Changes trusted profile data in tests, independently of purchase input. */
    public void setPassEligibility(long id, ips103.app.domain.value.MemberCategory category, boolean familyEligible) {
        byId.get(id).setCategory(category);
        byId.get(id).setFamilyEligible(familyEligible);
    }

    /** {@inheritDoc} */
    @Override
    public void deactivate(Member member) {
        Member stored = byId.get(member.getId());
        if (stored == null || stored.getVersion() != member.getVersion())
            throw new UnexpectedException("Member " + member.getId() + " changed since it was read");
        member.setActive(false);
        member.setVersion(stored.getVersion() + 1);
        byId.put(member.getId(), copyOf(member));
    }

    Map<Long, Member> snapshot() {
        Map<Long, Member> copies = new LinkedHashMap<>();
        byId.forEach((id, member) -> copies.put(id, copyOf(member)));
        return copies;
    }

    void restore(Map<Long, Member> state) {
        byId.clear();
        byId.putAll(state);
    }

    /** A copy of a stored member, with the current personal data of its person. */
    private Member read(Member stored) {
        Person person = people.get(stored.getPersonId());
        return new Member(stored.getId(), stored.getVersion(), person.getId(), person.getVersion(),
                person.getNif(), person.getName(), person.getSurname(), person.getEmail(),
                person.getAddressLine1(), person.getAddressLine2(), stored.isActive(), stored.getCategory(), stored.isFamilyEligible());
    }

    private static Member copyOf(Member member) {
        return new Member(member.getId(), member.getVersion(), member.getPersonId(), member.getPersonVersion(),
                member.getNif(), member.getName(), member.getSurname(), member.getEmail(),
                member.getAddressLine1(), member.getAddressLine2(), member.isActive(), member.getCategory(), member.isFamilyEligible());
    }
}
