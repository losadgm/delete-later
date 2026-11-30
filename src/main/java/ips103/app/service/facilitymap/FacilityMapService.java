package ips103.app.service.facilitymap;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.value.FacilityOccupancy;
import ips103.app.domain.value.FacilityType;
import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.value.TicketType;
import ips103.app.service.exceptions.BusinessException;

/**
 * Use cases of the club map: what each role may see of every facility.
 */
public interface FacilityMapService {

    /**
     * Returns how every facility is now and whether it can be booked today, for
     * the club: only the rules of the time and of the facilities count.
     *
     * @return the status of each facility.
     * @throws BusinessException if the session may not see the map.
     */
    List<FacilityStatus> statuses() throws BusinessException;

    /**
     * Returns how every facility is now and whether a member can book it today: the
     * rules of the member count too, such as the 24 hours from another booking.
     *
     * @param memberId the member signed in.
     * @return the status of each facility.
     * @throws BusinessException if the session may not see the map or is not that
     *                           member.
     */
    List<FacilityStatus> statusesOf(long memberId) throws BusinessException;

    /**
     * Returns the tickets of the facilities that are not resolved yet, with only
     * what tells them apart: the staff sees them on the map whether or not they take
     * part in them.
     *
     * @return the unresolved tickets, by facility and oldest first.
     * @throws BusinessException if the session may not see the tickets.
     */
    List<FacilityTicket> tickets() throws BusinessException;

    /**
     * Returns how the staff is allocated to every facility: the team that covers
     * it, and for each of its members whether they work now and how many tickets
     * they hold.
     *
     * @return the allocation of each facility.
     * @throws BusinessException if the session may not see the allocation.
     */
    List<FacilityStaffing> staffing() throws BusinessException;

    /**
     * The staff allocated to a facility.
     *
     * @param facilityId the facility.
     * @param team       the team that covers it, empty while no team does.
     */
    record FacilityStaffing(long facilityId, Optional<TeamInfo> team) {

        /** Checks that nothing is missing. */
        public FacilityStaffing {
            assert team != null : "the team cannot be null";
        }
    }

    /**
     * A work team and its active members.
     *
     * @param teamId  the team.
     * @param name    its name.
     * @param members its active employees, by id.
     */
    record TeamInfo(long teamId, String name, List<StaffMember> members) {

        /** Copies the members and checks that nothing is missing. */
        public TeamInfo {
            assert name != null : "the name cannot be null";
            members = List.copyOf(members);
        }

        /** @return how many of its members work now. */
        public long onDuty() {
            return members.stream().filter(StaffMember::onDutyNow).count();
        }
    }

    /**
     * An employee of a team as the administrator allocates them.
     *
     * @param employeeId      the employee.
     * @param fullName        their name and surname.
     * @param email           their email, which tells namesakes apart.
     * @param onDutyNow       whether their schedule has them working now and no
     *                        approved time off keeps them away today.
     * @param unclosedTickets how many tickets assigned to them are not closed.
     */
    record StaffMember(long employeeId, String fullName, String email, boolean onDutyNow, int unclosedTickets) {

        /** Checks that nothing is missing. */
        public StaffMember {
            assert fullName != null && email != null : "the name and the email cannot be null";
        }
    }

    /**
     * The basic details of a ticket of a facility that is not closed yet.
     *
     * @param ticketId    the ticket.
     * @param facilityId  the facility it is about.
     * @param type        what it is about.
     * @param status      how far it has gone, never closed.
     * @param openedOn    the day it was opened.
     * @param description what it reports, whole.
     */
    record FacilityTicket(long ticketId, long facilityId, TicketType type, TicketStatus status,
            LocalDate openedOn, String description) {

        /** Checks that nothing is missing. */
        public FacilityTicket {
            assert type != null && status != null && openedOn != null && description != null : "the ticket is whole";
        }
    }

    /**
     * How a facility is now and whether it can be booked today. The two are apart:
     * a facility can be open and full, or closed now and bookable later today. Both
     * come from the rules that book, as the timeline of bookings shows them.
     *
     * @param facilityId    the facility.
     * @param code          its stable key on the club map.
     * @param name          its name.
     * @param type          what kind of facility it is.
     * @param capacity      the most members it holds, empty while not known.
     * @param opens         when it opens every day it opens.
     * @param closes        when it closes.
     * @param open          whether the club is open now.
     * @param closedReasons why it is closed now, as codes of the rules; empty when open.
     * @param occupancy     how busy the hour under way is.
     * @param placesTaken   the places individual bookings take in the hour under way.
     * @param staffed       whether a work team looks after it: without one it cannot
     *                      be booked.
     * @param bookableFrom  the first hour of today that can still be booked, if any.
     * @param reasons       why no hour of today can be booked, as codes of the rules;
     *                      empty when one can.
     */
    record FacilityStatus(long facilityId, String code, String name, FacilityType type,
            Optional<Integer> capacity, LocalTime opens, LocalTime closes, boolean open, List<String> closedReasons,
            FacilityOccupancy occupancy, long placesTaken, boolean staffed, Optional<LocalDateTime> bookableFrom,
            List<String> reasons) {

        /** Copies the reasons and checks that nothing is missing. */
        public FacilityStatus {
            assert code != null && name != null && type != null && capacity != null : "the facility is whole";
            assert opens != null && closes != null && occupancy != null && bookableFrom != null
                    : "the status is whole";
            closedReasons = List.copyOf(closedReasons);
            reasons = List.copyOf(reasons);
        }

        /** @return whether some hour of today can still be booked. */
        public boolean bookableToday() {
            return bookableFrom.isPresent();
        }
    }
}
