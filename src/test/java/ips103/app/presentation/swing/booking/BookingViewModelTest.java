package ips103.app.presentation.swing.booking;

import static ips103.app.domain.validation.booking.TestSlots.hours;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Facility;
import ips103.app.domain.value.FacilityType;
import ips103.app.domain.validation.booking.Stretch;
import ips103.app.domain.value.BookingKind;
import ips103.app.service.booking.BookingService.Attendee;
import ips103.app.service.booking.BookingService.BookableMember;
import ips103.app.service.booking.BookingService.BookingSummary;
import ips103.app.service.booking.BookingService.BookingSummary.State;
import ips103.app.service.booking.BookingService.FacilityDay;
import ips103.app.service.booking.BookingService.HourSlot;
import ips103.app.service.booking.BookingService.Reason;

/**
 * Unit tests of the state of the bookings window.
 */
class BookingViewModelTest {
    private static final long ME = 1;
    private static final LocalDateTime START = LocalDateTime.of(2026, 11, 3, 10, 0);
    private static final List<BookableMember> MEMBERS = List.of(
            new BookableMember(1, Optional.of("ana"), "Ana L.", 7, java.util.Map.of(7L,7)),
            new BookableMember(2, Optional.of("bea1"), "Bea L.", 0, java.util.Map.of()),
            new BookableMember(3, Optional.empty(), "Bea L.", 4, java.util.Map.of(7L,4)));

    @Test
    void balancesAndAttendeeRowsFollowTheFacilityAndRefreshWithoutChangingLabels() {
        var previous = ips103.app.presentation.utils.i18n.Messages.locale();
        try {
            ips103.app.presentation.utils.i18n.Messages.setLocale(java.util.Locale.ENGLISH);
            var model = new BookingViewModel(ME,5);
            var facilities = List.of(new Facility(7,1,"Gym",null,20,"gym",FacilityType.GYM),
                    new Facility(9,1,"Swimming pool",null,25,"pool",FacilityType.POOL));
            var members = List.of(new BookableMember(1,Optional.of("ana"),"Ana L.",7,java.util.Map.of(7L,2,9L,5)),
                    new BookableMember(2,Optional.of("bea1"),"Bea L.",4,java.util.Map.of(9L,4)));
            model.setData(facilities,members,7);
            String bea = members.get(1).label();
            assertEquals(2,model.usesLeft(7));
            assertEquals(5,model.usesLeft(9));
            assertEquals(Optional.of(0),model.usesOfLabel(bea,7));
            assertEquals(Optional.of(4),model.usesOfLabel(bea,9));
            assertEquals("Total uses (all facilities): 7",model.balanceText(Optional.empty()));
            assertEquals("Gym: 2 uses left",model.balanceText(Optional.of(7L)));
            assertTrue(model.attendeeBalanceText(bea,Optional.of(7L)).contains("0 uses for this facility"));
            assertTrue(model.attendeeBalanceText(bea,Optional.empty()).contains("4 total uses (all facilities)"));
            assertEquals(List.of(ME,2L),model.attendees(List.of(bea)));
            model.setData(facilities,List.of(
                    new BookableMember(1,Optional.of("ana"),"Ana L.",6,java.util.Map.of(7L,1,9L,5)),members.get(1)),6);
            assertEquals(1,model.usesLeft(7));
            assertEquals(5,model.usesLeft(9));
            ips103.app.presentation.utils.i18n.Messages.setLocale(java.util.Locale.forLanguageTag("es"));
            assertEquals("Piscina: 5 usos restantes",model.balanceText(Optional.of(9L)));
            assertTrue(model.attendeeBalanceText(bea,Optional.of(9L)).contains("4 usos para esta instalación"));
        } finally { ips103.app.presentation.utils.i18n.Messages.setLocale(previous); }
    }

    @Test
    void tellsWhyTheHoursOfTheFormCannotBeBooked() {
        BookingViewModel model = loaded();
        LocalDateTime nine = LocalDateTime.of(2026, 11, 5, 9, 0);
        model.setAvailability(List.of(day(nine.toLocalDate(), List.of(),
                hour(nine, List.of(reason("booking.facility.full")), List.of(reason("booking.facility.full"))),
                hour(nine.plusHours(3), List.of(reason("booking.attendee.tooClose")), List.of()))));

        assertEquals(List.of(), model.problemsWith(7, hours(nine.plusHours(1))));
        assertEquals(List.of(reason("booking.facility.full")), model.problemsWith(7, hours(nine)));
        assertEquals(List.of(reason("booking.attendee.tooClose")), model.problemsWith(7, hours(nine.plusHours(3))),
                "too close as the first hour");
        assertEquals(List.of(), model.problemsWith(7, hours(nine.plusHours(1), nine.plusHours(3))),
                "but it can follow a first hour before it");
        assertEquals(List.of(reason("booking.time.onTheHour")), model.problemsWith(7, hours(nine.plusMinutes(30))),
                "the rules of the schedule come alone");
        assertEquals(List.of(), model.problemsWith(7, hours(nine.plusDays(1))),
                "a day that is not loaded says nothing: the booking checks it");

        model.setFormAvailability(List.of(day(nine.toLocalDate().plusDays(1),
                List.of(reason("booking.attendee.noUses")))));
        assertEquals(List.of(reason("booking.attendee.noUses")), model.problemsWith(7, hours(nine.plusDays(1))),
                "the day of the form is checked while the timeline looks at another one");
    }

    @Test
    void saysWhichAttendeeOfTheGroupStopsTheHours() {
        BookingViewModel model = loaded();
        LocalDateTime nine = LocalDateTime.of(2026, 11, 5, 9, 0);
        Reason beas = new Reason("booking.attendee.tooClose", Optional.of(3L));
        model.setAvailability(List.of(day(nine.toLocalDate(), List.of(),
                hour(nine, List.of(beas, reason("booking.attendee.tooClose")), List.of()))));

        assertEquals(List.of(beas, reason("booking.attendee.tooClose")), model.problemsWith(7, hours(nine)),
                "the same rule, once for bea and once for the member");
    }

    /** A day of the facility 7 with every hour free but the ones given. */
    private static FacilityDay day(LocalDate date, List<Reason> dayReasons, HourSlot... special) {
        List<HourSlot> hours = new java.util.ArrayList<>();
        for (int hour = 8; hour < 20; hour++) {
            LocalDateTime start = date.atTime(hour, 0);
            hours.add(Arrays.stream(special).filter(slot -> slot.start().equals(start)).findFirst()
                    .orElse(hour(start, List.of(), List.of())));
        }
        return new FacilityDay(new Facility(7, 1, "Gym", null, 4, "test", FacilityType.OTHER), date.atTime(8, 0), date.atTime(20, 0), hours,
                dayReasons);
    }

    private static HourSlot hour(LocalDateTime start, List<Reason> asFirst, List<Reason> afterFirst) {
        return new HourSlot(start, start.plusHours(1), 0, false, false, asFirst, afterFirst);
    }

    private static Reason reason(String code) {
        return new Reason(code);
    }

    private static BookingViewModel loaded() {
        BookingViewModel model = new BookingViewModel(ME, 5);
        model.setData(List.of(), MEMBERS, 5);
        return model;
    }

    /** A booking as the service sends it, with the first reason it cannot change, as the rules give it. */
    private static BookingSummary booking(long bookerId, State state) {
        Attendee ana = new Attendee(ME, Optional.of("ana"), "Ana L.", false);
        Attendee bea = new Attendee(2, Optional.of("bea1"), "Bea L.", false);
        List<String> cannotChange = state == State.CANCELLED ? List.of("booking.cancelled")
                : state == State.DONE ? List.of("booking.done")
                        : bookerId != ME ? List.of("booking.notBooker") : List.of();
        return new BookingSummary(1, 1, 1, "Gym", BookingKind.GROUP, List.of(new Stretch(START, START.plusHours(1))), state,
                bookerId == ME ? ana : bea, List.of(ana, bea), START.minusDays(1), START.minusDays(1), cannotChange);
    }

}
