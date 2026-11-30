package ips103.app.persistence.sql.impl.gateway;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.ResultSetHandler;
import org.apache.commons.dbutils.handlers.ScalarHandler;

import ips103.app.domain.entity.CourseWaitingEntry;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.SqlQueries;
import lombok.SneakyThrows;

/** Persistent course queues, ordered by monotonically increasing entry IDs. */
public final class CourseWaitingGateway {
    private final QueryRunner runner = new QueryRunner();

    /** Appends an entry and assigns its generated FIFO identity. */
    @SneakyThrows
    public void insert(Connection connection, CourseWaitingEntry entry) {
        Number id = runner.insert(connection, SqlQueries.get("courseWaiting.insert"), new ScalarHandler<Number>(),
                entry.getMemberId(), entry.getCourseId(), entry.getJoinedOn().toString());
        if (id == null) throw new PersistenceException("No ID generated for waiting entry");
        entry.setId(id.longValue());
    }

    /** Finds a member's current entry in a course. */
    @SneakyThrows
    public Optional<CourseWaitingEntry> find(Connection connection, long memberId, long courseId) {
        return runner.query(connection, SqlQueries.get("courseWaiting.find"), rows(), memberId, courseId)
                .stream().findFirst();
    }

    /** Lists the entries of a member, in every course. */
    @SneakyThrows
    public List<CourseWaitingEntry> findOf(Connection connection, long memberId) {
        return runner.query(connection, SqlQueries.get("courseWaiting.findOf"), rows(), memberId);
    }

    /** Lists entries of a course in FIFO order. */
    @SneakyThrows
    public List<CourseWaitingEntry> list(Connection connection, long courseId) {
        return runner.query(connection, SqlQueries.get("courseWaiting.list"), rows(), courseId);
    }

    /** Calculates a one-based position from current queue entries. */
    @SneakyThrows
    public OptionalInt position(Connection connection, long memberId, long courseId) {
        Number position = runner.query(connection, SqlQueries.get("courseWaiting.position"),
                new ScalarHandler<Number>(), memberId, courseId);
        return position == null ? OptionalInt.empty() : OptionalInt.of(position.intValue());
    }

    /** Deletes an entry if it still exists. */
    @SneakyThrows
    public boolean delete(Connection connection, long id) {
        return runner.update(connection, SqlQueries.get("courseWaiting.delete"), id) == 1;
    }

    private static ResultSetHandler<List<CourseWaitingEntry>> rows() {
        return result -> {
            List<CourseWaitingEntry> found = new ArrayList<>();
            while (result.next())
                found.add(new CourseWaitingEntry(result.getLong("id"), result.getLong("memberId"),
                        result.getLong("courseId"), LocalDate.parse(result.getString("joinedOn"))));
            return found;
        };
    }
}
