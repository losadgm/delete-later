package ips103.app.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Mutable source of truth for the local date and time, for development and
 * tests.
 */
public final class MutableClock extends Clock {
    private volatile Clock delegate = Clock.systemDefaultZone();

    /** Returns the clock to the system time. */
    public void reset() {
        delegate = Clock.systemDefaultZone();
    }

    /**
     * Freezes the clock at the given instant and zone.
     *
     * @param instant instant the clock returns.
     * @param zone    zone of the clock.
     */
    public void set(Instant instant, ZoneId zone) {
        delegate = Clock.fixed(instant, zone);
    }

    /**
     * Freezes the clock at the given local date-time and zone.
     *
     * @param dateTime local date-time the clock returns.
     * @param zone     zone of the clock.
     */
    public void set(LocalDateTime dateTime, ZoneId zone) {
        delegate = Clock.fixed(dateTime.atZone(zone).toInstant(), zone);
    }

    /**
     * Moves the clock by the given duration.
     *
     * @param duration duration to add to the current instant.
     */
    public void shift(Duration duration) {
        delegate = Clock.offset(delegate, duration);
    }

    /**
     * Makes the clock run from the given instant, advancing with the system
     * clock.
     *
     * @param instant instant the clock starts from.
     */
    public void runFrom(Instant instant) {
        delegate = Clock.offset(Clock.systemDefaultZone(), Duration.between(Instant.now(), instant));
    }

    /** {@inheritDoc} */
    @Override
    public ZoneId getZone() {
        return delegate.getZone();
    }

    /** {@inheritDoc} */
    @Override
    public Clock withZone(ZoneId zone) {
        return delegate.withZone(zone);
    }

    /** {@inheritDoc} */
    @Override
    public Instant instant() {
        return delegate.instant();
    }
}
