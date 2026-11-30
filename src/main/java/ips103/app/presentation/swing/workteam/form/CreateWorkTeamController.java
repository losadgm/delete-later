package ips103.app.presentation.swing.workteam.form;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.validation.ValidationResult;
import ips103.app.presentation.swing.CrashDialog;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;
import ips103.app.service.workteam.WorkTeamService.CreatedWorkTeam;

/** Loads choices and creates teams using the identities behind the displayed text. */
public final class CreateWorkTeamController {
    private final CompositionRoot root;
    private final CreateWorkTeamView view;
    private final Map<String, Long> employees = new LinkedHashMap<>();
    private final Map<String, Long> facilities = new LinkedHashMap<>();
    private final Map<String, Schedule> schedules = new LinkedHashMap<>();
    private boolean saved;
    private final Consumer<CreatedWorkTeam> onCreated;

    public CreateWorkTeamController(CompositionRoot root, CreateWorkTeamView view) {
        this(root, view, view::showCreated);
    }

    CreateWorkTeamController(CompositionRoot root, CreateWorkTeamView view, Consumer<CreatedWorkTeam> onCreated) {
        this.root = root;
        this.view = view;
        this.onCreated = onCreated;
        view.setSubmitAction(this::submit);
        view.members().setSelectionChangedAction(this::refreshSchedules);
    }

    /** Opens the form with employee and facility search suggestions. */
    public static CreateWorkTeamView open(ViewChain chain, CompositionRoot root) {
        CreateWorkTeamView view = new CreateWorkTeamView(chain);
        CreateWorkTeamController controller = new CreateWorkTeamController(root, view);
        if (!controller.loadChoices()) {
            view.dispose();
            return view;
        }
        chain.attach(view, view::retranslate);
        view.setVisible(true);
        return view;
    }

    /** Builds the window and fills it, without showing it: it is modal, so showing it blocks. */
    private static java.util.Optional<CreateWorkTeamView> prepare(ViewChain chain, CompositionRoot root) {
        CreateWorkTeamView view = new CreateWorkTeamView(chain);
        CreateWorkTeamController controller = new CreateWorkTeamController(root, view);
        if (!controller.loadChoices()) {
            view.dispose();
            return java.util.Optional.empty();
        }
        chain.attach(view, view::retranslate);
        return java.util.Optional.of(view);
    }

    boolean loadChoices() {
        try {
            employees.clear();
            facilities.clear();
            root.employees.listActiveEmployees().stream().filter(employee -> employee.getWorkTeamId() == null)
                    .forEach(employee -> employees.put(
                    employee.getName() + " " + employee.getSurname() + " - " + employee.getNif(), employee.getId()));
            root.tickets.listFacilities().stream().filter(facility -> facility.getWorkTeamId() == null)
                    .forEach(facility -> facilities.put(facility.getName(), facility.getId()));
            view.members().setSuggestions(List.copyOf(employees.keySet()));
            view.facilities().setSuggestions(List.copyOf(facilities.keySet()));
            return true;
        } catch (BusinessException error) {
            view.showBusinessError(error);
            return false;
        } catch (UnexpectedException fatal) {
            view.dispose();
            CrashDialog.show(fatal);
            return false;
        }
    }

    void submit() {
        if (saved)
            return;
        try {
            List<Long> memberIds = ids(view.members().selectedItems(), employees, "members");
            List<Long> facilityIds = ids(view.facilities().selectedItems(), facilities, "facilities");
            CreatedWorkTeam team = root.workTeams.create(memberIds, facilityIds);
            saved = true;
            onCreated.accept(team);
            view.dispose();
        } catch (BusinessException error) {
            view.showBusinessError(error);
        } catch (UnexpectedException fatal) {
            view.dispose();
            CrashDialog.show(fatal);
        }
    }

    private void refreshSchedules() {
        for (String member : view.members().selectedItems()) {
            Long employeeId = employees.get(member);
            if (employeeId == null || schedules.containsKey(member))
                continue;
            try {
                schedules.put(member, root.employees.scheduleOfEmployee(employeeId));
            } catch (BusinessException error) {
                view.showBusinessError(error);
            } catch (UnexpectedException fatal) {
                view.dispose();
                CrashDialog.show(fatal);
                return;
            }
        }
        view.showMemberSchedules(schedules);
    }

    private static List<Long> ids(List<String> labels, Map<String, Long> choices, String property)
            throws BusinessException {
        if (labels.stream().anyMatch(label -> !choices.containsKey(label)))
            throw new BusinessException(ValidationResult.valid().add(property, "workTeam." + property + ".unavailable"));
        return labels.stream().map(choices::get).toList();
    }

    /**
     * Opens the form with a facility already chosen.
     *
     * @param chain      chain of views the window belongs to.
     * @param root       composition root of the application.
     * @param facilityId the facility the team is for.
     * @return the window that was opened.
     */
    public static java.util.Optional<CreateWorkTeamView> open(ViewChain chain, CompositionRoot root,
            long facilityId) {
        java.util.Optional<CreateWorkTeamView> prepared = prepare(chain, root);
        if (prepared.isEmpty())
            return java.util.Optional.empty();
        CreateWorkTeamView view = prepared.get();
        try {
            root.tickets.listFacilities().stream().filter(facility -> facility.getId() == facilityId).findFirst()
                    .ifPresent(facility -> view.facilities()
                            .setSelectedItems(java.util.List.of(facility.getName())));
        } catch (ips103.app.service.exceptions.BusinessException error) {
            view.showBusinessError(error);
        }
        // The facility is chosen before showing the window, which is modal and blocks until closed.
        view.setVisible(true);
        return java.util.Optional.of(view);
    }

}
