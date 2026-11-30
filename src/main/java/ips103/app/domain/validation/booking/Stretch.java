package ips103.app.domain.validation.booking;

import java.time.LocalDateTime;

/**
 * A stretch of time a booking would take, from its start, included, to its end,
 * excluded.
 *
 * @param start when it starts.
 * @param end   when it ends.
 */
public record Stretch(LocalDateTime start, LocalDateTime end) {

    /** Checks that both ends are there; their order is a rule, not an invariant. */
    public Stretch {
        assert start != null && end != null : "the stretch needs both ends";
    }

    /**
     * Tells whether a moment falls inside the stretch.
     *
     * @param moment the moment.
     * @return {@code true} from the start, included, to the end, excluded.
     */
    public boolean covers(LocalDateTime moment) {
        assert moment != null : "the moment cannot be null";
        return !moment.isBefore(start) && moment.isBefore(end);
    }
}
