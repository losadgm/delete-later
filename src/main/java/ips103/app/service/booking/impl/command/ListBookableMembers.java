package ips103.app.service.booking.impl.command;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import ips103.app.domain.entity.Member;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.auth.session.Session;
import ips103.app.service.booking.BookingService.BookableMember;
import ips103.app.service.booking.impl.command.utils.MemberHandles;

/**
 * Command that lists the members who can attend a booking, those with an active
 * membership who do not object to being found, each shown as little as lets the
 * booker recognise them, with the uses left on their passes. The member who books
 * always finds themselves.
 */
@RequiresPermission(Permission.BOOK_FACILITY)
public final class ListBookableMembers implements Command<List<BookableMember>> {
    private final Session session;

    /**
     * Creates the command.
     *
     * @param session session of the member who books.
     */
    public ListBookableMembers(Session session) {
        assert session != null : "the session cannot be null";
        this.session = session;
    }

    /**
     * Lists the members.
     *
     * @param work operations available during the command.
     * @return the members, by surname and name.
     */
    @Override
    public List<BookableMember> execute(UnitOfWork work) {
        Set<Long> hidden = work.forPeople().findNotFindable();
        Optional<Long> self = session.personId();
        return work.forMembers().findAll().stream().filter(Member::isActive)
                .filter(member -> !hidden.contains(member.getPersonId())
                        || self.equals(Optional.of(member.getPersonId())))
                .map(member -> {
                    var balances = work.forPasses().findWithUsesOf(member.getId()).stream().collect(
                            java.util.stream.Collectors.groupingBy(pass -> pass.getFacilityId(),
                                    java.util.stream.Collectors.summingInt(pass -> pass.getUsesLeft())));
                    return new BookableMember(member.getId(), MemberHandles.usernameOf(work, member),
                            MemberHandles.shortNameOf(member), balances.values().stream().mapToInt(Integer::intValue).sum(),
                            balances);
                })
                .toList();
    }
}
