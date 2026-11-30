package ips103.app.presentation.swing.timetable;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import ips103.app.domain.entity.WorkPeriod;
import ips103.app.domain.value.WorkdayType;
import ips103.app.presentation.utils.i18n.Messages;

/**
 * State of the interactive weekly timetable: one work period per day at most.
 */
public final class WeekTimetableModel {
    private static final List<DayOfWeek> DAYS = List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY);

    private final Map<DayOfWeek, WorkPeriod> periods = new EnumMap<>(DayOfWeek.class);
    private final Set<DayOfWeek> errors = EnumSet.noneOf(DayOfWeek.class);
    private boolean weekError;
    private final List<Consumer<List<WorkPeriod>>> listeners = new ArrayList<>();
    private WorkdayType workdayType;

    /** @return the days drawn in the timetable, from Monday to Saturday. */
    public List<DayOfWeek> days() {
        return DAYS;
    }

    /**
     * Returns the name of a day.
     *
     * @param day day of the week.
     * @return the name of the day, to show in the timetable.
     */
    public String dayName(DayOfWeek day) {
        return Messages.text("day." + day.name().toLowerCase(Locale.ENGLISH), day.toString());
    }

    /** @return the chosen workday type, {@code Optional.empty()} if none yet. */
    public Optional<WorkdayType> workdayType() {
        return Optional.ofNullable(workdayType);
    }

    /**
     * @return the minutes that a work period lasts, 0 if there is no workday type.
     */
    public int durationMinutes() {
        return workdayType == null ? 0 : workdayType.hoursPerDay() * 60;
    }

    /**
     * @return the minutes that the shortest work period can last, 0 if there is no
     *         workday type.
     */
    public int minDurationMinutes() {
        return durationMinutes();
    }

    /**
     * @return the minutes that the longest work period can last, 0 if there is no
     *         workday type.
     */
    public int maxDurationMinutes() {
        return durationMinutes();
    }

    /**
     * @return {@code true} if the work periods can be stretched, which is not the
     *         case yet.
     */
    public boolean isResizable() {
        return false;
    }

    /**
     * Returns the work period of a day.
     *
     * @param day day of the week.
     * @return the work period of the day, {@code Optional.empty()} if the day is
     *         free.
     */
    public Optional<WorkPeriod> period(DayOfWeek day) {
        return Optional.ofNullable(periods.get(day));
    }

    /** @return the days that have a work period, from Monday to Saturday. */
    public List<DayOfWeek> daysWithPeriods() {
        return DAYS.stream().filter(periods::containsKey).toList();
    }

    /** @return the work periods of the week, from Monday to Saturday. */
    public List<WorkPeriod> periods() {
        return DAYS.stream().map(periods::get).filter(Objects::nonNull).toList();
    }

    /**
     * Sets the workday type and fits the periods already placed to its duration.
     *
     * @param type workday type, {@code null} while the user has not chosen one.
     */
    public void setWorkdayType(WorkdayType type) {
        this.workdayType = type;
        if (type != null)
            periods.values().forEach(period -> fit(period, durationMinutes()));
        changed();
    }

    /**
     * Places a work period on its day, replacing the one it had.
     *
     * @param period work period to place.
     */
    public void put(WorkPeriod period) {
        assert period != null : "period cannot be null";

        periods.put(period.getDay(), period);
        errors.remove(period.getDay());
        changed();
    }

    /**
     * Leaves a day without work period.
     *
     * @param day day of the week.
     */
    public void remove(DayOfWeek day) {
        periods.remove(day);
        errors.remove(day);
        changed();
    }

    /**
     * Replaces all the periods, to load a week that already existed.
     *
     * @param newPeriods work periods to place.
     */
    public void setPeriods(List<WorkPeriod> newPeriods) {
        assert newPeriods != null : "the periods cannot be null";

        periods.clear();
        errors.clear();
        newPeriods.forEach(period -> periods.put(period.getDay(), period));
        changed();
    }

    /**
     * Registers a listener of the changes of the week.
     *
     * @param listener listener that receives the new periods.
     */
    public void addChangeListener(Consumer<List<WorkPeriod>> listener) {
        listeners.add(listener);
    }

    /** Forgets the days marked as wrong. */
    public void clearErrors() {
        errors.clear();
        weekError = false;
    }

    /** Marks the whole week as wrong, to outline the timetable. */
    public void markWeekError() {
        weekError = true;
    }

    /** @return {@code true} if the whole week is marked as wrong. */
    public boolean hasWeekError() {
        return weekError;
    }

    /**
     * Marks a day as wrong, to highlight it.
     *
     * @param day day of the week.
     */
    public void markError(DayOfWeek day) {
        errors.add(day);
    }

    /**
     * Checks whether a day is marked as wrong.
     *
     * @param day day of the week.
     * @return {@code true} if the day is marked as wrong.
     */
    public boolean hasError(DayOfWeek day) {
        return errors.contains(day);
    }

    private void changed() {
        weekError = false;
        List<WorkPeriod> snapshot = periods();
        listeners.forEach(listener -> listener.accept(snapshot));
    }

    private static void fit(WorkPeriod period, int durationMinutes) {
        int start = period.getStart().getHour() * 60 + period.getStart().getMinute();
        int lastStart = TimetableGeometry.LAST_MINUTE - durationMinutes;
        if (start > lastStart)
            start = lastStart;
        period.setStart(LocalTime.of(start / 60, start % 60));
        int end = start + durationMinutes;
        period.setEnd(LocalTime.of(end / 60, end % 60));
    }
}
