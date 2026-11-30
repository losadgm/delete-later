package ips103.app.presentation.swing.employee.list;

import java.util.List;
import java.util.Optional;

import javax.swing.JOptionPane;

import ips103.app.AppProperties;
import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.value.EmployeeCriteria;
import ips103.app.domain.value.Page;
import ips103.app.domain.value.WorkdayType;
import ips103.app.presentation.swing.CrashDialog;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.employee.form.EmployeeFormController;
import ips103.app.presentation.swing.employee.form.EmployeeFormViewModel;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;

/**
 * Controller of the employee list window: loads the pages and opens the create,
 * edit and delete windows.
 */
public final class EmployeeListController {
    private final ViewChain chain;
    private final CompositionRoot root;
    private final EmployeeListViewModel model;
    private final EmployeeListView view;

    /**
     * Creates the controller and wires the actions of the window.
     *
     * @param chain chain of views the window belongs to.
     * @param root  composition root of the application: the use cases.
     * @param model state of the window.
     * @param view  window that shows the list.
     */
    public EmployeeListController(ViewChain chain, CompositionRoot root, EmployeeListViewModel model,
            EmployeeListView view) {
        assert chain != null : "the chain cannot be null";
        assert root != null : "the root cannot be null";
        assert model != null : "model cannot be null";
        assert view != null : "view cannot be null";

        this.chain = chain;
        this.root = root;
        this.model = model;
        this.view = view;
        view.setSearchAction(this::search);
        view.setWorkdayTypeAction(this::filterByWorkdayType);
        view.setSortAction(this::sortBy);
        view.setPageAction(this::goToPage);
        view.setAddAction(this::addEmployee);
        view.setEditAction(this::editEmployee);
        view.setDeleteAction(this::deleteEmployee);
        reload(0);
    }

    /**
     * Opens the window of the list, wired with its controller.
     *
     * @param chain chain of views the window belongs to.
     * @param root  composition root of the application: the use cases.
     * @return the window that was opened.
     */
    public static EmployeeListView open(ViewChain chain, CompositionRoot root) {
        assert chain != null : "the chain cannot be null";

        EmployeeListViewModel model = new EmployeeListViewModel(AppProperties.getInt("employees.pagesize"));
        EmployeeListView view = new EmployeeListView(chain, model);
        new EmployeeListController(chain, root, model, view);
        chain.attach(view, view::retranslate);
        view.openMaximized();
        return view;
    }

    private void search(String text) {
        model.criteria().setText(text == null ? "" : text.trim());
        reload(0);
    }

    private void filterByWorkdayType(Optional<WorkdayType> workdayType) {
        model.criteria().setWorkdayType(workdayType);
        reload(0);
    }

    private void sortBy(EmployeeCriteria.SortableColumns column, boolean ascending) {
        model.criteria().setSort(column);
        model.criteria().setAscending(ascending);
        reload(0);
    }

    private void goToPage(int page) {
        reload(Math.max(0, page));
    }

    private void addEmployee() {
        openForm(new EmployeeFormViewModel());
    }

    private void editEmployee(Employee employee) {
        assert employee != null : "employee cannot be null";
        try {
            Schedule schedule = root.employees.scheduleOfEmployee(employee.getId());
            openForm(new EmployeeFormViewModel(employee, schedule));
        } catch (BusinessException error) {
            view.showError(error.getMessage());
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
        }
    }

    private void deleteEmployee(Employee employee) {
        assert employee != null : "employee cannot be null";
        int answer = JOptionPane.showConfirmDialog(view,
                Messages.format("list.confirmDelete.message", employee.getName()),
                Messages.text("list.confirmDelete.title"), JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
        if (answer != JOptionPane.YES_OPTION)
            return;
        try {
            root.employees.deleteEmployee(employee.getId());
            reload(model.pageNumber());
            if (model.employees().isEmpty() && model.hasPrevious())
                reload(model.pageNumber() - 1);
        } catch (BusinessException error) {
            view.showError(error.getMessage());
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
        }
    }

    private void openForm(EmployeeFormViewModel formModel) {
        EmployeeFormController.open(chain, root, formModel, saved -> {
            view.retranslate();
            reload(0);
        });
    }

    private void reload(int pageNumber) {
        try {
            Page<Employee> page = root.employees.pageOfEmployees(model.criteria(), pageNumber, model.pageSize());
            model.setResult(pageNumber, page, Optional.empty());
        } catch (BusinessException error) {
            model.setResult(pageNumber, new Page<>(List.of(), pageNumber, model.pageSize(), 0),
                    Optional.of(error.getMessage()));
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
        }
    }
}
