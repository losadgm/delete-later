package ips103.app.persistence.memory;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.Stream;

import ips103.app.domain.entity.Course;
import ips103.app.domain.entity.CourseEnrollment;
import ips103.app.domain.entity.CourseWaitingEntry;
import ips103.app.persistence.exceptions.PersistenceException;

import ips103.app.domain.value.MemberCourse;
import ips103.app.domain.value.EnrolledCourse;
import ips103.app.domain.value.Period;
import ips103.app.persistence.Enrollments;

/**
 * Enrollment history and FIFO queues with transaction snapshots for service tests.
 */
public final class InMemoryEnrollments implements Enrollments {
    private final InMemoryCourses courses;
    private final Map<Long, CourseEnrollment> episodes = new LinkedHashMap<>();
    private final Map<Long, CourseWaitingEntry> waiting = new LinkedHashMap<>();
    private long nextEnrollmentId = 1;
    private long nextWaitingId = 1;

    public InMemoryEnrollments(InMemoryCourses courses) { this.courses = courses; }

    @Override
    public void create(CourseEnrollment enrollment) {
        if (enrollment.getCancelledOn() != null)
            throw new IllegalArgumentException("A new enrollment must be active");
        if (findActive(enrollment.getMemberId(), enrollment.getCourseId()).isPresent())
            throw new PersistenceException("Duplicate active course enrollment");
        java.util.Objects.requireNonNull(enrollment.getEnrolledOn());
        enrollment.setId(nextEnrollmentId++);
        enrollment.setVersion(1);
        episodes.put(enrollment.getId(), copy(enrollment));
    }

    @Override
    public Optional<CourseEnrollment> findActive(long memberId, long courseId) {
        return findHistory(memberId, courseId).stream().filter(e -> e.getCancelledOn() == null).findFirst();
    }

    @Override
    public List<CourseEnrollment> findActiveOf(long memberId) {
        return episodes.values().stream().filter(e -> e.getMemberId() == memberId && e.getCancelledOn() == null)
                .sorted(Comparator.comparingLong(CourseEnrollment::getId)).map(InMemoryEnrollments::copy).toList();
    }

    @Override
    public List<CourseEnrollment> findHistory(long memberId, long courseId) {
        return episodes.values().stream().filter(e -> e.getMemberId() == memberId && e.getCourseId() == courseId)
                .sorted(Comparator.comparingLong(CourseEnrollment::getId)).map(InMemoryEnrollments::copy).toList();
    }

    @Override
    public int countActive(long courseId) {
        return (int) episodes.values().stream()
                .filter(e -> e.getCourseId() == courseId && e.getCancelledOn() == null).count();
    }

    @Override
    public boolean cancel(long enrollmentId, int version, LocalDate cancelledOn) {
        java.util.Objects.requireNonNull(cancelledOn);
        CourseEnrollment stored = episodes.get(enrollmentId);
        if (stored == null || stored.getVersion() != version || stored.getCancelledOn() != null) return false;
        if (cancelledOn.isBefore(stored.getEnrolledOn()))
            throw new PersistenceException("Cancellation cannot precede enrollment");
        stored.setCancelledOn(cancelledOn);
        stored.setVersion(version + 1);
        return true;
    }

    @Override
    public void addWaiting(CourseWaitingEntry entry) {
        if (findWaiting(entry.getMemberId(), entry.getCourseId()).isPresent())
            throw new PersistenceException("Duplicate course waiting entry");
        java.util.Objects.requireNonNull(entry.getJoinedOn());
        entry.setId(nextWaitingId++);
        waiting.put(entry.getId(), copy(entry));
    }

    @Override
    public Optional<CourseWaitingEntry> findWaiting(long memberId, long courseId) {
        return waiting.values().stream().filter(w -> w.getMemberId() == memberId && w.getCourseId() == courseId)
                .findFirst().map(InMemoryEnrollments::copy);
    }

    @Override
    public List<CourseWaitingEntry> findWaitingOf(long memberId) {
        return waiting.values().stream().filter(w -> w.getMemberId() == memberId)
                .sorted(Comparator.comparingLong(CourseWaitingEntry::getId)).map(InMemoryEnrollments::copy).toList();
    }

    @Override
    public List<CourseWaitingEntry> listWaiting(long courseId) {
        return waiting.values().stream().filter(w -> w.getCourseId() == courseId)
                .sorted(Comparator.comparingLong(CourseWaitingEntry::getId)).map(InMemoryEnrollments::copy).toList();
    }

    @Override
    public OptionalInt waitingPosition(long memberId, long courseId) {
        List<CourseWaitingEntry> entries = listWaiting(courseId);
        for (int i = 0; i < entries.size(); i++)
            if (entries.get(i).getMemberId() == memberId) return OptionalInt.of(i + 1);
        return OptionalInt.empty();
    }

    @Override public boolean removeWaiting(long entryId) { return waiting.remove(entryId) != null; }

    /** {@inheritDoc} */
    @Override
    public List<EnrolledCourse> findToPay(Period period) {
        Map<String, EnrolledCourse> charges = new LinkedHashMap<>();
        for (CourseEnrollment enrollment : episodes.values()) {
            courses.findById(enrollment.getCourseId()).filter(c -> overlaps(enrollment, c, period))
                    .ifPresent(c -> charges.put(enrollment.getMemberId() + ":" + c.getId(),
                            new EnrolledCourse(enrollment.getMemberId(), c.getName(), c.getMonthlyFeeCents())));
        }
        return charges.values().stream().sorted(Comparator.comparingLong(EnrolledCourse::memberId)
                .thenComparing(EnrolledCourse::course)).toList();
    }

    /** {@inheritDoc} */
    @Override
    public List<MemberCourse> findOfMember(long memberId) {
        return episodes.values().stream().filter(e -> e.getMemberId() == memberId)
                .map(e -> courses.findById(e.getCourseId()).map(c -> new MemberCourse(c.getName(), e.getEnrolledOn(),
                        Optional.ofNullable(e.getCancelledOn()), c.getStartDate(), c.getEndDate(),
                        c.getMonthlyFeeCents())))
                .flatMap(Optional::stream)
                .sorted(Comparator.comparing(MemberCourse::startDate).reversed().thenComparing(MemberCourse::course))
                .toList();
    }

    private static boolean overlaps(CourseEnrollment episode, Course course, Period period) {
        LocalDate start = Stream.of(episode.getEnrolledOn(), course.getStartDate(), period.start())
                .max(Comparator.naturalOrder()).orElseThrow();
        LocalDate end = Stream.of(episode.getCancelledOn() == null ? course.getEndDate() : episode.getCancelledOn(),
                course.getEndDate(), period.end()).min(Comparator.naturalOrder()).orElseThrow();
        return !start.isAfter(end);
    }

    Snapshot snapshot() {
        Map<Long, CourseEnrollment> savedEpisodes = new LinkedHashMap<>();
        episodes.forEach((id, episode) -> savedEpisodes.put(id, copy(episode)));
        Map<Long, CourseWaitingEntry> savedWaiting = new LinkedHashMap<>();
        waiting.forEach((id, entry) -> savedWaiting.put(id, copy(entry)));
        return new Snapshot(savedEpisodes, savedWaiting, nextEnrollmentId, nextWaitingId);
    }

    void restore(Snapshot snapshot) {
        episodes.clear();
        snapshot.episodes().forEach((id, episode) -> episodes.put(id, copy(episode)));
        waiting.clear();
        snapshot.waiting().forEach((id, entry) -> waiting.put(id, copy(entry)));
        nextEnrollmentId = snapshot.nextEnrollmentId();
        nextWaitingId = snapshot.nextWaitingId();
    }

    record Snapshot(Map<Long, CourseEnrollment> episodes, Map<Long, CourseWaitingEntry> waiting,
            long nextEnrollmentId, long nextWaitingId) { }

    private static CourseEnrollment copy(CourseEnrollment e) {
        return new CourseEnrollment(e.getId(), e.getVersion(), e.getMemberId(), e.getCourseId(),
                e.getEnrolledOn(), e.getCancelledOn());
    }

    private static CourseWaitingEntry copy(CourseWaitingEntry e) {
        return new CourseWaitingEntry(e.getId(), e.getMemberId(), e.getCourseId(), e.getJoinedOn());
    }
}
