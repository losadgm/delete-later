package ips103.app.domain.validation.booking;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/** Slots for the tests, written as the hours they take. */
public final class TestSlots {

    private TestSlots() {
    }

    /**
     * @param starts when each hour starts.
     * @return a slot of one hour for each, as they are, even if two touch.
     */
    public static List<Stretch> hours(LocalDateTime... starts) {
        return Arrays.stream(starts).map(start -> new Stretch(start, start.plusHours(1))).toList();
    }

    /**
     * @param starts when each hour starts.
     * @return the slots those hours make, the ones next to each other joined.
     */
    public static List<Stretch> slots(LocalDateTime... starts) {
        return BookingPolicy.slotsOf(List.of(starts));
    }
}
