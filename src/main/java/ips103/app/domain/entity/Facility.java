package ips103.app.domain.entity;

import java.util.Optional;

import ips103.app.domain.value.FacilityType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

/** A facility that is managed by a workteam. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Facility {
    private long id;
    private int version;
    @NonNull
    private String name;
    /** Null until the facility is assigned to its first team. */
    private Long workTeamId;
    /** The most members a booking of the facility may have; null while not known. */
    private Integer capacity;
    /** The stable key that places the facility on the club map. */
    @NonNull
    private String code = "";
    /** What kind of facility it is. */
    @NonNull
    private FacilityType type = FacilityType.OTHER;

    public void setWorkTeamId(Long workTeamId) {
        this.workTeamId = workTeamId;
    }

    public void setWorkTeamId(long workTeamId) {
        this.workTeamId = workTeamId;
    }

    /**
     * The most members a booking of the facility may have, when the club knows it.
     *
     * @return the capacity, or empty while it is not known.
     */
    public Optional<Integer> knownCapacity() {
        return Optional.ofNullable(capacity);
    }
}
