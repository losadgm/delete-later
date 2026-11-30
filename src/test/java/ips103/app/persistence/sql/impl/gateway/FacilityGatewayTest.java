package ips103.app.persistence.sql.impl.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Facility;
import ips103.app.domain.value.FacilityType;
import ips103.app.persistence.sql.impl.utils.Database;

/**
 * Integration tests of the facility gateway against the database.
 */
class FacilityGatewayTest {
    private Connection connection;
    private final FacilityGateway facilities = new FacilityGateway();

    @BeforeEach
    void createTheDatabase() {
        Database database = new Database();
        database.createDatabase();
        database.loadData();
        connection = database.getConnection();
    }

    @AfterEach
    void closeTheConnection() throws Exception {
        if (connection != null)
            connection.close();
    }

    @Test
    void readsTheCodeAndTheTypeOfEveryFacility() {
        Map<String, FacilityType> types = facilities.findAll(connection).stream()
                .collect(Collectors.toMap(Facility::getCode, Facility::getType));

        assertEquals(Map.of("gym", FacilityType.GYM, "swimming-pool", FacilityType.POOL, "padel-court",
                FacilityType.COURT, "football-court", FacilityType.FIELD), types);
    }

    @Test
    void readsTheCodeOfOneFacility() {
        Facility any = facilities.findAll(connection).get(0);

        assertEquals(any.getCode(), facilities.findById(connection, any.getId()).orElseThrow().getCode());
    }
}
