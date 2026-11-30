package ips103.app.presentation.swing.facilitymap;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.geom.Area;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import ips103.app.domain.value.FacilityOccupancy;
import ips103.app.domain.value.FacilityType;
import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.value.TicketType;
import ips103.app.presentation.swing.facilitymap.layout.ClubMap;
import ips103.app.presentation.swing.facilitymap.layout.MapFacility;
import ips103.app.service.facilitymap.FacilityMapService.FacilityTicket;
import ips103.app.service.facilitymap.FacilityMapService.FacilityStatus;

/**
 * Tests of the state of the club map window.
 */
class FacilityMapViewModelTest {
    /** The hour the statuses of the tests look at. */
    private static final java.time.LocalDateTime HOUR = java.time.LocalDateTime.of(2026, 11, 10, 11, 0);

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 3, 10, 30);

    private final FacilityMapViewModel model = new FacilityMapViewModel(map("gym", "court", "sauna"), true, false,
            Set.of(FacilityAction.BOOK, FacilityAction.CREATE_TEAM));
    private final FacilityStatus gym = status(1, "gym", FacilityType.GYM);
    private final FacilityStatus court = status(2, "court", FacilityType.COURT);
    private final FacilityStatus hall = status(3, "hall", FacilityType.OTHER);

    @Test
    void marksTheFacilitiesWhoseTicketsAppearedSinceTheLastReading() {
        model.setReading(List.of(gym, court), List.of(ticket(10, 1)), List.of(), NOW);

        model.setReading(List.of(gym, court), List.of(ticket(10, 1), ticket(11, 2)), List.of(), NOW);

        assertEquals(Set.of("court"), model.fresh());
        assertEquals(List.of(11L), model.ticketsOf(2).stream().map(FacilityTicket::ticketId).toList());
    }

    private static ClubMap map(String... codes) {
        List<MapFacility> facilities = new java.util.ArrayList<>();
        for (int index = 0; index < codes.length; index++)
            facilities.add(new MapFacility(codes[index], new Area(new Rectangle2D.Double(index * 100, 0, 90, 90)),
                    new Point2D.Double(index * 100 + 45, 45)));
        return new ClubMap(400, 100, (graphics, width, height) -> {
        }, Optional.empty(), facilities);
    }

    private static FacilityStatus status(long id, String code, FacilityType type) {
        return new FacilityStatus(id, code, code, type, Optional.of(4), LocalTime.of(8, 0), LocalTime.of(20, 0), true,
                List.of(), FacilityOccupancy.FREE, 0, true, Optional.of(HOUR), List.of());
    }

    private static FacilityTicket ticket(long ticketId, long facilityId) {
        return new FacilityTicket(ticketId, facilityId, TicketType.INSTALLATIONS, TicketStatus.OPEN,
                LocalDate.of(2026, 11, 3), "Broken");
    }
}
