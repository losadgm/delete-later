package ips103.app.presentation.swing.employee.list;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.value.EmployeeCriteria;
import ips103.app.domain.value.Page;

/**
 * State of the employee list window: its criteria, the current page and the
 * result of the last search.
 */
public final class EmployeeListViewModel {
    private final int pageSize;
    private final EmployeeCriteria criteria = new EmployeeCriteria();
    private final List<Runnable> listeners = new ArrayList<>();
    private int pageNumber = 0;
    private Page<Employee> page;
    private Optional<String> error = Optional.empty();

    /**
     * Creates the state of the list.
     *
     * @param pageSize employees per page.
     */
    public EmployeeListViewModel(int pageSize) {
        assert pageSize > 0 : "page size must be positive: " + pageSize;
        this.pageSize = pageSize;
        this.page = new Page<>(List.of(), 0, pageSize, 0);
    }

    /** @return the criteria in use. */
    public EmployeeCriteria criteria() {
        return criteria;
    }

    /** @return the number of the page being shown, starting at 0. */
    public int pageNumber() {
        return pageNumber;
    }

    /** @return the employees per page. */
    public int pageSize() {
        return pageSize;
    }

    /** @return the employees of the current page. */
    public List<Employee> employees() {
        return page.getContent();
    }

    /** @return the total of employees that match the criteria. */
    public long totalElements() {
        return page.getTotalElements();
    }

    /** @return the number of pages of the current result. */
    public int totalPages() {
        return page.totalPages();
    }

    /** @return whether there is a page before the current one. */
    public boolean hasPrevious() {
        return page.hasPrevious();
    }

    /** @return whether there is a page after the current one. */
    public boolean hasNext() {
        return page.hasNext();
    }

    /** @return the position of the first row shown, 0 if the list is empty. */
    public int firstResult() {
        return totalElements() == 0 ? 0 : pageNumber * pageSize + 1;
    }

    /** @return the position of the last row shown. */
    public int lastResult() {
        return pageNumber * pageSize + page.getContent().size();
    }

    /** @return the error of the last search, if any. */
    public Optional<String> error() {
        return error;
    }

    /**
     * Replaces the result of the list and notifies the listeners.
     *
     * @param pageNumber number of the page shown, starting at 0.
     * @param page       page with the employees to show.
     * @param error      error of the search, if any.
     */
    public void setResult(int pageNumber, Page<Employee> page, Optional<String> error) {
        assert pageNumber >= 0 : "page number must be zero or positive: " + pageNumber;
        assert page != null : "page cannot be null";

        this.pageNumber = pageNumber;
        this.page = page;
        this.error = error == null ? Optional.empty() : error;
        notifyListeners();
    }

    /** Runs the given action every time the list changes. */
    public void addListener(Runnable listener) {
        assert listener != null : "listener cannot be null";
        listeners.add(listener);
    }

    private void notifyListeners() {
        listeners.forEach(Runnable::run);
    }
}
