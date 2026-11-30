package ips103.app.persistence;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.value.BookingCriteria;
import ips103.app.domain.value.Page;

/**
 * Access to the bookings of the facilities, each one with its attendees and its slots.
 */
public interface Bookings {

    /**
     * Saves a new booking with its attendees and its slots.
     *
     * @param booking booking to save; the ids and versions are assigned to it and
     *                to its attendees.
     * @return the saved booking.
     */
    Booking save(Booking booking);

    /**
     * Returns a booking with its attendees and its slots.
     *
     * @param id id of the booking.
     * @return the booking, or {@code Optional.empty()} if there is none.
     */
    Optional<Booking> findById(long id);

    /**
     * Returns the active bookings of a facility with a slot that shares time with a
     * range.
     *
     * @param facilityId id of the facility.
     * @param from       start of the range.
     * @param to         end of the range.
     * @return the overlapping bookings, whole, by start.
     */
    List<Booking> findActiveOverlapping(long facilityId, LocalDateTime from, LocalDateTime to);

    /**
     * Returns the active bookings of a facility that start in a range, such as a day.
     *
     * @param facilityId id of the facility.
     * @param from       first start included.
     * @param to         first start no longer included.
     * @return the bookings, whole: attendees and slots, by start.
     */
    List<Booking> findActiveOfFacilityBetween(long facilityId, LocalDateTime from, LocalDateTime to);

    /**
     * Returns the bookings a member attends, latest first.
     *
     * @param memberId id of the member.
     * @return the bookings, whole: attendees and slots.
     */
    List<Booking> findOfMember(long memberId);

    /**
     * Returns the active bookings a member attends that start strictly inside a range.
     *
     * @param memberId id of the member.
     * @param from     start of the range, excluded.
     * @param to       end of the range, excluded.
     * @return the bookings, whole: attendees and slots, by start.
     */
    List<Booking> findActiveOfMemberBetween(long memberId, LocalDateTime from, LocalDateTime to);

    /**
     * Saves the status and the attendees of a booking; its slots never change.
     *
     * @param booking booking to save; its new version is assigned to it.
     */
    void update(Booking booking);

    /**
     * Returns a page of the bookings a member attends that match a criteria, in its
     * order.
     *
     * @param memberId id of the member.
     * @param criteria filter and sort of the bookings.
     * @param now      current date and time, which tells the bookings that are done.
     * @param page     page number, starting at 0.
     * @param size     bookings per page.
     * @return the page, with its attendees, its position and the total of bookings
     *         that match.
     */
    Page<Booking> findPageOfMember(long memberId, BookingCriteria criteria, LocalDateTime now, int page, int size);

    /**
     * Counts the bookings a member attends that match a criteria and come before a
     * booking in its order, which is where that booking falls in the list.
     *
     * @param memberId id of the member.
     * @param criteria filter and sort of the bookings.
     * @param now      current date and time, which tells the bookings that are done.
     * @param booking  the booking whose position is wanted.
     * @return how many bookings come before it.
     */
    long countOfMemberBefore(long memberId, BookingCriteria criteria, LocalDateTime now, Booking booking);
}
