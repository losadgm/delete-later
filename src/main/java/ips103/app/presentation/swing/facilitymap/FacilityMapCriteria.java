package ips103.app.presentation.swing.facilitymap;

import java.util.Optional;

import ips103.app.domain.value.FacilityType;
import ips103.app.service.facilitymap.FacilityMapService.FacilityStatus;

/**
 * The filters of the club map: a facility that does not meet all of them is dimmed,
 * not hidden, so the map keeps its shape. One filter is about the facility, open or
 * closed now; the other about its bookings, whether it can still be booked today.
 *
 * @param type     the kind of facility, or empty for any.
 * @param open     open or closed now, or empty for either.
 * @param bookable bookable today or not, or empty for either.
 */
public record FacilityMapCriteria(Optional<FacilityType> type, Optional<Boolean> open, Optional<Boolean> bookable) {

    /** Every facility counts. */
    public static final FacilityMapCriteria ANY = new FacilityMapCriteria(Optional.empty(), Optional.empty(),
            Optional.empty());

    /** Checks that nothing is missing. */
    public FacilityMapCriteria {
        assert type != null && open != null && bookable != null : "the filters cannot be null";
    }

    /**
     * Returns whether a facility meets every filter.
     *
     * @param status how the facility is.
     * @return whether it stays lit on the map.
     */
    public boolean matches(FacilityStatus status) {
        assert status != null : "the status cannot be null";
        return type.map(wanted -> wanted == status.type()).orElse(true)
                && open.map(wanted -> wanted == status.open()).orElse(true)
                && bookable.map(wanted -> wanted == status.bookableToday()).orElse(true);
    }

    /** @return whether some filter is set. */
    public boolean filters() {
        return type.isPresent() || open.isPresent() || bookable.isPresent();
    }
}
