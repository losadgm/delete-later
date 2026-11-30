package ips103.app.service.auth.owner;

import lombok.Value;
import lombok.experimental.Accessors;

/**
 * Member that owns the data an operation works with.
 */
@Value
@Accessors(fluent = true)
public class MemberOwner implements Owner {
    long id;

    /**
     * Creates the owner of a member.
     *
     * @param id id of the member.
     */
    public MemberOwner(long id) {
        assert id > 0 : "the id must be positive: " + id;
        this.id = id;
    }
}
