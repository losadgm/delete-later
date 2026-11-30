package ips103.app.service.auth.owner;

import lombok.Value;
import lombok.experimental.Accessors;

/**
 * Person that owns the data an operation works with, whatever roles they hold.
 */
@Value
@Accessors(fluent = true)
public class PersonOwner implements Owner {
    long id;

    /**
     * Creates the owner of a person.
     *
     * @param id id of the person.
     */
    public PersonOwner(long id) {
        assert id > 0 : "the id must be positive: " + id;
        this.id = id;
    }
}
