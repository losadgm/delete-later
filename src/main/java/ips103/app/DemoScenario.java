package ips103.app;

import java.util.List;

/**
 * The scenarios the demo data can be loaded in: the same club, people, bookings and
 * tickets, with its facilities more or less covered by work teams, to try each
 * feature in the state it needs. Every scenario is the scripts it runs, in order,
 * all of them in {@code demos/}: the common base first, then what the scenario adds.
 */
public enum DemoScenario {
    /** Every facility has a team, so all of them can be booked. */
    STAFFED(DemoScenario.BASE, "/demos/staffed.sql"),
    /** Only the padel court has a team: the others cannot be booked yet. */
    PARTLY_STAFFED(DemoScenario.BASE, "/demos/partly-staffed.sql"),
    /** No facility has a team, for the administrator to create them. */
    UNSTAFFED(DemoScenario.BASE),
    /** Four member course states and a persistent three-member FIFO queue. */
    COURSE_ENROLLMENT(DemoScenario.BASE, "/demos/staffed.sql", "/demos/course-enrollment.sql");

    /** The people, members, passes, bookings and tickets every scenario starts from. */
    private static final String BASE = "/demos/base.sql";

    private final List<String> scripts;

    DemoScenario(String... scripts) {
        this.scripts = List.of(scripts);
    }

    /** @return the scripts of the class path the scenario runs over the initial data, in order. */
    public List<String> scripts() {
        return scripts;
    }
}
