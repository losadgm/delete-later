package ips103.app.domain.entity;

import java.time.LocalDate;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A place in a course queue. Persisted IDs determine FIFO order within a course;
 * the join date is informational and is not precise enough to order entries.
 * Positions are calculated from current entries, never stored here.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CourseWaitingEntry {
    private long id;
    private long memberId;
    private long courseId;
    private LocalDate joinedOn;
}
