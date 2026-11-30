package ips103.app.service.booking.impl.command.utils;

import ips103.app.domain.entity.BookingAttendee;
import ips103.app.domain.entity.Pass;
import ips103.app.persistence.UnitOfWork;

/**
 * What the commands of the bookings do with the uses of the attendees: spend one
 * when a member attends, give it back when they no longer do. Whether a member may
 * attend is a rule of {@code BookingPolicy}.
 */
public final class Attendance {

    private Attendance() {
    }

    /**
     * Spends a use from the member's oldest available pass for the booked facility.
     *
     * @param work     operations available during the command.
     * @param memberId member who attends.
     * @param facilityId facility being booked.
     * @return the attendee, with the pass the use came from.
     */
    public static BookingAttendee spend(UnitOfWork work, long memberId, long facilityId) {
        Pass pass = work.forPasses().findWithUsesOf(memberId, facilityId).get(0);
        pass.spendUse();
        work.forPasses().update(pass);
        return new BookingAttendee(0, 0, 0, memberId, pass.getId());
    }

    /**
     * Gives back the use of an attendee to the pass it came from.
     *
     * @param work     operations available during the command.
     * @param attendee attendee who no longer attends.
     */
    public static void giveBack(UnitOfWork work, BookingAttendee attendee) {
        work.forPasses().findById(attendee.getPassId()).ifPresent(pass -> {
            pass.returnUse();
            work.forPasses().update(pass);
        });
    }
}
