package ips103.app.persistence.sql.impl;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.handlers.BeanListHandler;
import org.apache.commons.dbutils.handlers.ScalarHandler;

import ips103.app.domain.entity.WorkTeam;
import ips103.app.persistence.WorkTeams;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.SqlQueries;

/** Work team storage on the current transaction's connection. */
public final class SqlWorkTeams implements WorkTeams {
    private final Connection connection;
    private final QueryRunner runner = new QueryRunner();

    public SqlWorkTeams(Connection connection) {
        this.connection = connection;
    }

    @Override
    public boolean nameExists(String name) {
        try {
            return runner.query(connection, SqlQueries.get("workTeam.nameExists"),
                    new ScalarHandler<Number>(), name).longValue() > 0;
        } catch (SQLException error) {
            throw new PersistenceException("Cannot look up work team", error);
        }
    }

    @Override
    public long create(String name) {
        try {
            runner.update(connection, SqlQueries.get("workTeam.insert"), name);
            return runner.query(connection, "SELECT last_insert_rowid()", new ScalarHandler<Number>()).longValue();
        } catch (SQLException error) {
            throw new PersistenceException("Cannot create work team", error);
        }
    }
        @Override
    public Optional<WorkTeam> findById(long id) {
        try {
            return runner.query(connection, SqlQueries.get("workTeam.findById"),
                    new BeanListHandler<>(WorkTeam.class), id).stream().findFirst();
        } catch (SQLException error) {
            throw new PersistenceException("Cannot read work team " + id, error);
        }
    }
    
    @Override
    public List<WorkTeam> findAll() {
        try {
            return runner.query(connection, SqlQueries.get("workTeam.findAll"), new BeanListHandler<>(WorkTeam.class));
        } catch (SQLException error) {
            throw new PersistenceException("Cannot list work teams", error);
        }
    }
}
