package ips103.app.presentation.swing.facilitymap.layout;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Facility;
import ips103.app.persistence.sql.impl.gateway.FacilityGateway;
import ips103.app.persistence.sql.impl.utils.Database;

/**
 * Checks, against the database, that the default club map shows every facility
 * the initial data creates and nothing else.
 */
class ClubMapCoverageSqlTest {

    @Test
    void showsEveryFacilityOfTheInitialData() throws Exception {
        Database database = new Database();
        database.createDatabase();
        database.loadData();
        Set<String> stored;
        try (Connection connection = database.getConnection()) {
            stored = new FacilityGateway().findAll(connection).stream().map(Facility::getCode)
                    .collect(Collectors.toSet());
        }

        Set<String> drawn = ClubMapReader.read(MapSource.resolve("")).facilities().stream().map(MapFacility::code)
                .collect(Collectors.toSet());

        assertEquals(stored, drawn);
    }
}
