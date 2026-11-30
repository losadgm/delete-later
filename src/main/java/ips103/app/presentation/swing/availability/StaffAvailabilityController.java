package ips103.app.presentation.swing.availability;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.stream.Collectors;

import ips103.app.CompositionRoot;
import ips103.app.domain.value.TimeRange;
import ips103.app.presentation.swing.CrashDialog;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.availability.EmployeeAvailability;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;

/** Connects the staff availability window to its use cases. */
public final class StaffAvailabilityController {
    private final CompositionRoot root;
    private final StaffAvailabilityView view;
    /** Range of the data on screen, so the details match the tables. */
    private TimeRange shown;

    public StaffAvailabilityController(CompositionRoot root, StaffAvailabilityView view) {
        assert root != null : "the root cannot be null";
        assert view != null : "view cannot be null";

        this.root = root;
        this.view = view;
        view.setShowAction(this::reload);
        view.setDetailsAction(this::openDetails);
        view.setRange(defaultRange());
        reload();
    }

    public static StaffAvailabilityView open(ViewChain chain, CompositionRoot root) {
        StaffAvailabilityView view = new StaffAvailabilityView(chain);
        new StaffAvailabilityController(root, view);
        chain.attach(view, view::retranslate);
        view.setVisible(true);
        return view;
    }

    /** Today, from the current hour for one hour. */
    private TimeRange defaultRange() {
        LocalDateTime now = LocalDateTime.now(root.clock);
        LocalDate day = now.toLocalDate();
        LocalTime start = now.toLocalTime().withMinute(0).withSecond(0).withNano(0);
        LocalTime end = start.getHour() < 23 ? start.plusHours(1) : LocalTime.of(23, 59);
        return new TimeRange(day, start, end);
    }

    void reload() {
        try {
            TimeRange range = view.range();
            var facilities = root.availability.byFacility(range);
            var teams = root.availability.byTeam(range);
            view.showByFacility(facilities);
            view.showByTeam(teams);
            shown = range;
        } catch (BusinessException error) {
            view.showError(messageOf(error));
        } catch (UnexpectedException fatal) {
            view.dispose();
            CrashDialog.show(fatal);
        }
    }

    void openDetails() {
        EmployeeAvailability selected = view.selectedEmployee().orElse(null);
        if (selected == null || shown == null)
            return;
        try {
            var details = root.availability.details(selected.employee().getId(), shown);
            EmployeeDetailsDialog.show(view, details);
        } catch (BusinessException error) {
            view.showError(messageOf(error));
        } catch (UnexpectedException fatal) {
            view.dispose();
            CrashDialog.show(fatal);
        }
    }

    private static String messageOf(BusinessException error) {
        return error.validation()
                .map(validation -> validation.errors().stream()
                        .map(rule -> Messages.text("validation." + rule.code()))
                        .collect(Collectors.joining("\n")))
                .orElse(error.getMessage());
    }
}