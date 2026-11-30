package ips103.app.presentation.swing.timetable;

import java.time.LocalTime;

import ips103.app.domain.entity.WorkPeriod;

/**
 * Maps the minutes of a day to the pixels of the timetable axis and back.
 */
public final class TimetableGeometry {
    /**
     * First minute of the axis: the earliest time at which a work period can start.
     */
    public static final int FIRST_MINUTE = minuteOf(WorkPeriod.EARLIEST_TIME);
    /** Last minute of the axis: the latest time at which a work period can end. */
    public static final int LAST_MINUTE = minuteOf(WorkPeriod.LATEST_TIME);
    /**
     * Minutes of each step when a time is moved with the mouse: a smaller step
     * cannot be reached by dragging. The floating menu still moves one minute at a
     * time.
     */
    public static final int SNAP_MINUTES = 5;
    /**
     * Smallest scale of the axis: with a shorter timetable the axis is scrolled
     * instead of squeezed.
     */
    private static final double MINIMUM_PIXELS_PER_MINUTE = 0.45;

    private final int firstMinute;
    private final int lastMinute;
    private final int snapMinutes;
    private double pixelsPerMinute;
    private int axisHeight;

    /**
     * Creates the geometry of a working day, moving the times in steps of minutes.
     */
    public TimetableGeometry() {
        this(FIRST_MINUTE, LAST_MINUTE, SNAP_MINUTES, MINIMUM_PIXELS_PER_MINUTE);
    }

    /**
     * Creates the geometry of an axis.
     *
     * @param firstMinute     first minute of the axis.
     * @param lastMinute      last minute of the axis.
     * @param snapMinutes     minutes of each step of the axis.
     * @param pixelsPerMinute pixels that one minute takes on the screen.
     */
    public TimetableGeometry(int firstMinute, int lastMinute, int snapMinutes, double pixelsPerMinute) {
        assert firstMinute >= 0 : "the first minute cannot be negative: " + firstMinute;
        assert lastMinute > firstMinute : "the last minute must be after the first one";
        assert snapMinutes > 0 : "the step must be positive: " + snapMinutes;
        assert pixelsPerMinute > 0 : "the scale must be positive: " + pixelsPerMinute;

        this.firstMinute = firstMinute;
        this.lastMinute = lastMinute;
        this.snapMinutes = snapMinutes;
        this.pixelsPerMinute = pixelsPerMinute;
        this.axisHeight = (int) Math.ceil(minutes() * pixelsPerMinute);
    }

    /**
     * Fits the axis into the height of the timetable, without going below the
     * smallest scale.
     *
     * @param availableHeight pixels left for the axis.
     */
    public void fitInto(int availableHeight) {
        axisHeight = Math.max(minimumHeight(), availableHeight);
        pixelsPerMinute = (double) axisHeight / minutes();
    }

    /**
     * Returns the height of the axis at the smallest scale.
     *
     * @return the smallest height in pixels of the axis.
     */
    public int minimumHeight() {
        return (int) Math.ceil(minutes() * MINIMUM_PIXELS_PER_MINUTE);
    }

    /** @return the first minute of the axis. */
    public int firstMinute() {
        return firstMinute;
    }

    /** @return the last minute of the axis. */
    public int lastMinute() {
        return lastMinute;
    }

    /** @return the minutes of each step of the axis. */
    public int snapMinutes() {
        return snapMinutes;
    }

    /** @return the pixels that one minute takes on the screen. */
    public double pixelsPerMinute() {
        return pixelsPerMinute;
    }

    /** @return the height in pixels of the axis. */
    public int height() {
        return axisHeight;
    }

    /**
     * Rounds a minute to the closest step of the axis.
     *
     * @param minute minute of the day.
     * @return the rounded minute.
     */
    public int snap(int minute) {
        return Math.round((float) minute / snapMinutes) * snapMinutes;
    }

    /**
     * Keeps a minute inside the axis.
     *
     * @param minute minute of the day.
     * @return the minute, moved to the closest limit if it was outside.
     */
    public int clamp(int minute) {
        return Math.max(firstMinute, Math.min(lastMinute, minute));
    }

    /**
     * Keeps the start of a period inside the axis, so that the period fits in the
     * day.
     *
     * @param startMinute     minute of the start.
     * @param durationMinutes minutes that the period lasts.
     * @return the start, snapped and moved if the period did not fit.
     */
    public int clampStart(int startMinute, int durationMinutes) {
        int lastStart = lastMinute - durationMinutes;
        if (lastStart < firstMinute)
            return firstMinute;
        return Math.max(firstMinute, Math.min(lastStart, snap(startMinute)));
    }

    /**
     * Returns the pixel of the axis where a minute is drawn.
     *
     * @param minute minute of the day.
     * @return the coordinate of the minute.
     */
    public int yOf(int minute) {
        return (int) Math.round((minute - firstMinute) * pixelsPerMinute);
    }

    /**
     * Returns the minute of the axis drawn in a pixel.
     *
     * @param y coordinate of the axis.
     * @return the minute of the coordinate, snapped and inside the axis.
     */
    public int minuteAt(int y) {
        return clamp(snap(firstMinute + (int) Math.round(y / pixelsPerMinute)));
    }

    /**
     * Returns the minutes of the day of a time.
     *
     * @param time time of the day.
     * @return the minutes from the start of the day.
     */
    public int minutesOf(LocalTime time) {
        return minuteOf(time);
    }

    private static int minuteOf(LocalTime time) {
        return time.getHour() * 60 + time.getMinute();
    }

    /**
     * Returns the time of the day of a minute.
     *
     * @param minute minutes from the start of the day.
     * @return the time of those minutes.
     */
    public LocalTime timeOf(int minute) {
        return LocalTime.of(minute / 60, minute % 60);
    }

    private int minutes() {
        return lastMinute - firstMinute + 1;
    }
}
