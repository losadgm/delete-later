package ips103.app.domain.entity;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.Set;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

/**
 * A course of the club: it runs between two dates, on the same days of every
 * week and always at the same time, in one facility and with one coach.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Course {
    private long id;

    private int version;

    /** The name of the course, which is also the activity it teaches. */
    @NonNull
    private String name = "";

    /** What a member pays each month the course runs, in cents. */
    private long monthlyFeeCents;

    /** The facility the sessions take place in. */
    private long facilityId;

    /** The employee who gives the course. */
    private long coachId;

    /** First day of the course. */
    private LocalDate startDate;

    /** Last day of the course, included. */
    private LocalDate endDate;

    /** The days of every week the course has a session. */
    @NonNull
    private Set<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);

    /** When every session starts. */
    private LocalTime sessionStart;

    /** How many hours every session lasts. */
    private int sessionHours;

    /** The most members that can join the course. */
    private int capacity;

    /** The fewest members the course needs. */
    private int quorum;
}