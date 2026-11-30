package ips103.app.domain.value;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * A page of results, with its position and the total, to move back and forth.
 */
@Data
@AllArgsConstructor
public class Page<T> {
    private final List<T> content;
    private final int number;
    private final int size;
    private final long totalElements;

    /** Number of pages, 0 if there are no elements. */
    public int totalPages() {
        return size == 0 ? 0 : (int) Math.ceil((double) totalElements / size);
    }

    /** Whether there is a page before this one. */
    public boolean hasPrevious() {
        return number > 0;
    }

    /** Whether there is a page after this one. */
    public boolean hasNext() {
        return number + 1 < totalPages();
    }
}