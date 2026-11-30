package ips103.app.presentation.swing.booking;

import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;

import ips103.app.domain.validation.booking.Stretch;

/** How the bookings window writes the slots of a booking: from start to end, in order. */
final class SlotTexts {
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm");

    private SlotTexts() {
    }

    /**
     * @param slot a slot.
     * @return its text, such as {@code 10:00 - 12:00}.
     */
    static String of(Stretch slot) {
        return HOUR.format(slot.start()) + " - " + HOUR.format(slot.end());
    }

    /**
     * @param slots some slots.
     * @return their texts, the first one first, separated by commas.
     */
    static String of(List<Stretch> slots) {
        return String.join(", ", slots.stream().sorted(Comparator.comparing(Stretch::start)).map(SlotTexts::of)
                .toList());
    }
}
