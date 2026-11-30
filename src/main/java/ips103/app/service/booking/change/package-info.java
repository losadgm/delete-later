/**
 * Changes to a booking after it is made: cancelling it and changing who attends.
 *
 * <p>
 * The feature is kept apart so it can be removed on its own: this package, the
 * permissions {@code CANCEL_BOOKING} and {@code CHANGE_ATTENDEES}, the field
 * {@code bookingChanges} of {@code CompositionRoot} and the actions of the
 * bookings window that call it.
 */
package ips103.app.service.booking.change;
