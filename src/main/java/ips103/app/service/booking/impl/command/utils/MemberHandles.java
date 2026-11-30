package ips103.app.service.booking.impl.command.utils;

import java.util.Optional;

import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.User;
import ips103.app.persistence.UnitOfWork;

/**
 * How one member is shown to another: their username, or their member number when
 * they have no account, and their name with the initial of their surname. Nothing
 * else, so a booking never hands out the email or the NIF of anyone.
 */
public final class MemberHandles {
    private MemberHandles() {
    }

    /**
     * @param work   operations available during the command.
     * @param member the member.
     * @return the username of the member, empty when they have no account.
     */
    public static Optional<String> usernameOf(UnitOfWork work, Member member) {
        return work.forUsers().findByPersonId(member.getPersonId()).map(User::getUsername);
    }

    /**
     * @param member the member.
     * @return their name and the initial of their surname, such as {@code Ana L.}.
     */
    public static String shortNameOf(Member member) {
        String surname = member.getSurname().trim();
        return surname.isEmpty() ? member.getName().trim() : member.getName().trim() + " " + surname.charAt(0) + ".";
    }
}
