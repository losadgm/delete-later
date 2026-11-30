package ips103.app.domain.entity;

import java.time.LocalDate;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One enrollment episode. Cancellation preserves the episode for monthly billing;
 * rejoining creates a new episode rather than reopening this one.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CourseEnrollment {
    private long id;
    private int version;
    private long memberId;
    private long courseId;
    private LocalDate enrolledOn;
    /** Null while enrolled; otherwise the inclusive last date of the episode. */
    private LocalDate cancelledOn;
}
