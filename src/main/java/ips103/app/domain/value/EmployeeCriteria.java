package ips103.app.domain.value;

import java.util.Optional;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Filter and sort of the employee list: a free-text search, an optional workday
 * type, a state and a sort.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class EmployeeCriteria {

    /** Columns of the employee list that can be sorted. */
    public enum SortableColumns {
        NAME, SURNAME, NIF, EMAIL
    }

    /** State of the employee to filter by; ANY means no filter. */
    public enum Status {
        ANY, ACTIVE, INACTIVE
    }

    /** Text searched in the nif, name, surname and email; empty means no search. */
    private String text = "";
    /** Workday type to filter by; empty means any type. */
    private Optional<WorkdayType> workdayType = Optional.empty();
    /**
     * State of the employee to filter by; active by default, so de-registered
     * employees are not listed.
     */
    private Status status = Status.ACTIVE;
    /** Column to sort by; surname by default. */
    private SortableColumns sort = SortableColumns.SURNAME;
    /** Whether the sort is ascending; false means descending. */
    private boolean ascending = true;
}
