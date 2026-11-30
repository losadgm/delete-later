package ips103.app.presentation.swing.employee.list;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.value.Page;

/**
 * Unit tests of the state of the employee list, without any window.
 *
 * <p>
 * La paginacion es lo unico que la ventana no puede deducir sola: que pagina se
 * esta viendo, si hay antes o despues, y que filas ocupa. Un error aqui enseña un
 * "1 a 20 de 40" que no es cierto.
 */
class EmployeeListViewModelTest {

    private static final int PAGE_SIZE = 20;

    @Test
    void theLastPageEndsAtTheLastEmployeeAndNotAtThePageSize() {
        EmployeeListViewModel model = new EmployeeListViewModel(PAGE_SIZE);
        model.setResult(2, page(2, 5, 45), Optional.empty());

        assertEquals(41, model.firstResult());
        assertEquals(45, model.lastResult(), "la ultima pagina acaba donde acaba la lista");
        assertTrue(model.hasPrevious());
        assertFalse(model.hasNext());
    }

    private static Page<Employee> page(int number, int size, long total) {
        List<Employee> content = java.util.stream.LongStream.rangeClosed(1, size)
                .mapToObj(id -> new Employee(id, 0, "0000000" + id + "J", "Ada", "Admin",
                        "ada" + id + "@example.com", "Street", "", 1L, null, true, 0L, 0))
                .toList();
        return new Page<>(content, number, PAGE_SIZE, total);
    }
}
