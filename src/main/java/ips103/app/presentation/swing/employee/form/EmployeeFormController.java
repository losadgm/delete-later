package ips103.app.presentation.swing.employee.form;

import java.util.function.Consumer;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Schedule;
import ips103.app.presentation.swing.CrashDialog;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;

/**
 * Controller of the create and edit employee window.
 */
public final class EmployeeFormController {
    private final CompositionRoot root;
    private final EmployeeFormViewModel model;
    private final EmployeeFormView view;
    private final Consumer<Employee> onSaved;

    /**
     * Creates the controller of the window.
     *
     * @param root    composition root of the application: the use cases.
     * @param model   state of the window.
     * @param view    window that shows the errors.
     * @param onSaved action to run with the employee that was saved.
     */
    public EmployeeFormController(CompositionRoot root, EmployeeFormViewModel model, EmployeeFormView view,
            Consumer<Employee> onSaved) {
        assert root != null : "the root cannot be null";
        assert model != null : "model cannot be null";
        assert view != null : "view cannot be null";
        assert onSaved != null : "the action cannot be null";

        this.root = root;
        this.model = model;
        this.view = view;
        this.onSaved = onSaved;
    }

    /**
     * Opens the window of an employee, wired with its controller; it blocks the
     * view
     * it was born from.
     *
     * @param chain   chain of views the window belongs to.
     * @param root    composition root of the application: the use cases.
     * @param model   state of the window.
     * @param onSaved action to run with the employee that was saved.
     * @return the window that was opened.
     */
    public static EmployeeFormView open(ViewChain chain, CompositionRoot root, EmployeeFormViewModel model,
            Consumer<Employee> onSaved) {
        return open(chain, root, model, onSaved, true);
    }

    /**
     * Opens the window of an employee, wired with its controller.
     *
     * @param chain        chain of views the window belongs to.
     * @param root         composition root of the application: the use cases.
     * @param model        state of the window.
     * @param onSaved      action to run with the employee that was saved.
     * @param blocksParent whether the window blocks the one it was born from.
     * @return the window that was opened.
     */
    public static EmployeeFormView open(ViewChain chain, CompositionRoot root, EmployeeFormViewModel model,
            Consumer<Employee> onSaved, boolean blocksParent) {
        assert chain != null : "the chain cannot be null";

        EmployeeFormView view = new EmployeeFormView(chain, model, blocksParent);
        EmployeeFormController controller = new EmployeeFormController(root, model, view, onSaved);
        view.setApplyAction(controller::apply);
        chain.attach(view, view::retranslate);
        view.setVisible(true);
        return view;
    }

    /** Creates or updates the employee with the data of the window. */
    public void apply() {
        Employee employee = model.toEmployee();
        Schedule schedule = model.toSchedule();
        try {
            Employee saved = model.isEditing() ? root.employees.editEmployee(employee, schedule)
                    : root.employees.createEmployee(employee, schedule);
            onSaved.accept(saved);
            view.dispose();
        } catch (BusinessException error) {
            view.showBusinessError(error);
        } catch (UnexpectedException fatal) {
            view.dispose();
            CrashDialog.show(fatal);
        }
    }
}
