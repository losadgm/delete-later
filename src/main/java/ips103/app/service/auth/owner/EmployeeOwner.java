package ips103.app.service.auth.owner;

import lombok.Value;
import lombok.experimental.Accessors;

/**
 * Employee that owns the data an operation works with.
 */
@Value
@Accessors(fluent = true)
public class EmployeeOwner implements Owner {
    long id;

    /**
     * Creates the owner of an employee.
     *
     * @param id id of the employee.
     */
    public EmployeeOwner(long id) {
        assert id > 0 : "the id must be positive: " + id;
        this.id = id;
    }
}
