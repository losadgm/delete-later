package ips103.app.presentation.swing.course;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Course;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Facility;
import ips103.app.presentation.swing.CrashDialog;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.core.ErrorTexts;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.course.CourseService.FreePlaces;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;

/**
 * Connects the form that creates a course, and its weekly calendar, to their use
 * cases.
 */
public final class CreateCourseController {
    private final CompositionRoot root;
    private final CreateCourseView view;
    private final List<Long> facilityIds = new ArrayList<>();
    /** Ids of the coaches the form offers now: the available ones. */
    private final List<Long> coachIds = new ArrayList<>();
    private final Map<Long, String> facilityNames = new HashMap<>();
    /** Names of every active employee, to name the coaches of the calendar. */
    private final Map<Long, String> coachNames = new HashMap<>();
    private LocalDate monday;
    private LocalDate followedStart;
    /** Time of the course the coaches offered were found for. */
    private Timing coachesTiming;
    /** Whether the form is being updated, so the changes it makes are not handled again. */
    private boolean updating;

    /** What decides the coaches who are available: dates, days and time. */
    private record Timing(LocalDate start, LocalDate end, Set<DayOfWeek> days, LocalTime time, int hours) {
    }

    /**
     * Creates the controller and wires the buttons and the fields of the form.
     *
     * @param root composition root of the application.
     * @param view form of the course.
     */
    public CreateCourseController(CompositionRoot root, CreateCourseView view) {
        assert root != null : "the root cannot be null";
        assert view != null : "view cannot be null";

        this.root = root;
        this.view = view;
        this.monday = mondayOf(LocalDate.now(root.clock));
        view.setSubmitAction(this::submit);
        view.setFormChangedAction(this::formChanged);
        view.setPreviousWeekAction(() -> showWeek(monday.minusWeeks(1)));
        view.setNextWeekAction(() -> showWeek(monday.plusWeeks(1)));
        view.showFreePlacesUnknown();
        view.showCoachesUnknown();
    }

    /**
     * Opens the form with the facilities to choose from and the calendar of the
     * current week.
     *
     * @param chain chain of views the window belongs to.
     * @param root  composition root of the application.
     * @return the window that was opened.
     */
    public static CreateCourseView open(ViewChain chain, CompositionRoot root) {
        CreateCourseView view = new CreateCourseView(chain);
        CreateCourseController controller = new CreateCourseController(root, view);
        if (!controller.loadChoices() || !controller.showWeek(controller.monday)) {
            view.dispose();
            return view;
        }
        controller.formChanged();
        chain.attach(view, view::retranslate);
        view.setVisible(true);
        return view;
    }

    /** Loads the facilities, with their capacity, and the names of the employees. */
    boolean loadChoices() {
        try {
            List<Facility> facilities = root.tickets.listFacilities();
            List<Employee> employees = root.employees.listActiveEmployees();
            facilityIds.clear();
            facilityNames.clear();
            coachNames.clear();
            for (Facility facility : facilities) {
                facilityIds.add(facility.getId());
                facilityNames.put(facility.getId(), facility.getName());
            }
            for (Employee employee : employees)
                coachNames.put(employee.getId(), employee.getName() + " " + employee.getSurname());
            updating = true;
            view.setFacilities(facilities.stream().map(facility -> facility.getName() + " ("
                    + facility.knownCapacity().map(String::valueOf).orElse("-") + ")").toList());
            return true;
        } catch (BusinessException error) {
            view.showLoadError(ErrorTexts.of(error));
            return false;
        } catch (UnexpectedException fatal) {
            view.dispose();
            CrashDialog.show(fatal);
            return false;
        } finally {
            updating = false;
        }
    }

    /**
     * Shows in the calendar the courses of a week.
     *
     * @param newMonday first day of the week.
     * @return {@code false} if the window had to close.
     */
    boolean showWeek(LocalDate newMonday) {
        try {
            List<Course> courses = root.courses.listBetween(newMonday, newMonday.plusDays(6));
            monday = newMonday;
            view.showWeek(monday, courses.stream().map(this::entryOf).toList());
            return true;
        } catch (BusinessException error) {
            view.showError(() -> ErrorTexts.of(error));
            return true;
        } catch (UnexpectedException fatal) {
            view.dispose();
            CrashDialog.show(fatal);
            return false;
        }
    }

    /**
     * Follows a change of the form: goes to the week the course starts, offers
     * the coaches available at its time, draws it in the calendar and counts the
     * places its facility has left.
     */
    void formChanged() {
        if (updating)
            return;
        updating = true;
        try {
            Course course = courseOfTheForm();
            LocalDate start = course.getStartDate();
            if (start != null && !start.equals(followedStart)) {
                followedStart = start;
                if (!showWeek(mondayOf(start)))
                    return;
            }
            Timing timing = timingOf(course);
            if (!timing.equals(coachesTiming)) {
                coachesTiming = timing;
                if (!refreshCoaches(course))
                    return;
                course = courseOfTheForm();
            }
            String name = course.getName().isBlank() ? Messages.text("course.week.preview") : course.getName();
            view.showPreview(new CourseWeekPanel.Entry(course, name, nameOf(facilityNames, course.getFacilityId()),
                    nameOf(coachNames, course.getCoachId())));
            showFreePlaces(course);
        } finally {
            updating = false;
        }
    }

    /** Creates the course written in the form and closes it. */
    void submit() {
        try {
            Course created = root.courses.create(courseOfTheForm());
            view.showCreated(created.getName());
            view.dispose();
        } catch (BusinessException error) {
            view.showError(() -> ErrorTexts.of(error));
        } catch (UnexpectedException fatal) {
            view.dispose();
            CrashDialog.show(fatal);
        }
    }

    /**
     * Offers only the coaches available at the time of the course, keeping the
     * chosen one if it still is.
     *
     * @return {@code false} if the window had to close.
     */
    private boolean refreshCoaches(Course course) {
        long chosen = idAt(coachIds, view.coachIndex());
        try {
            Optional<List<Employee>> found = root.courses.availableCoaches(course);
            coachIds.clear();
            if (found.isEmpty()) {
                view.setCoaches(List.of(), -1);
                view.showCoachesUnknown();
                return true;
            }
            List<Employee> coaches = found.get();
            coaches.forEach(coach -> coachIds.add(coach.getId()));
            view.setCoaches(coaches.stream()
                    .map(coach -> coach.getName() + " " + coach.getSurname() + " - " + coach.getNif()).toList(),
                    coachIds.indexOf(chosen));
            view.showCoachesFound(coaches.size());
            return true;
        } catch (BusinessException error) {
            view.showError(() -> ErrorTexts.of(error));
            return true;
        } catch (UnexpectedException fatal) {
            view.dispose();
            CrashDialog.show(fatal);
            return false;
        }
    }

    private void showFreePlaces(Course course) {
        try {
            Optional<FreePlaces> places = root.courses.freePlaces(course);
            if (places.isPresent())
                view.showFreePlaces(places.get().free(), places.get().capacity(),
                        course.getCapacity() <= places.get().free());
            else
                view.showFreePlacesUnknown();
        } catch (BusinessException error) {
            view.showFreePlacesUnknown();
        } catch (UnexpectedException fatal) {
            view.dispose();
            CrashDialog.show(fatal);
        }
    }

    private CourseWeekPanel.Entry entryOf(Course course) {
        return new CourseWeekPanel.Entry(course, course.getName(), nameOf(facilityNames, course.getFacilityId()),
                nameOf(coachNames, course.getCoachId()));
    }

    private Course courseOfTheForm() {
        Course course = new Course();
        course.setName(view.courseName().trim());
        course.setMonthlyFeeCents(view.feeCents());
        course.setFacilityId(idAt(facilityIds, view.facilityIndex()));
        course.setCoachId(idAt(coachIds, view.coachIndex()));
        course.setStartDate(view.startDate());
        course.setEndDate(view.endDate());
        course.setDays(view.chosenDays());
        course.setSessionStart(view.sessionStart());
        course.setSessionHours(view.sessionHours());
        course.setCapacity(view.capacity());
        course.setQuorum(view.quorum());
        return course;
    }

    private static Timing timingOf(Course course) {
        return new Timing(course.getStartDate(), course.getEndDate(), Set.copyOf(course.getDays()),
                course.getSessionStart(), course.getSessionHours());
    }

    /** The id of the chosen item, 0 when none is chosen: the use case asks for it. */
    private static long idAt(List<Long> ids, int index) {
        return index < 0 || index >= ids.size() ? 0 : ids.get(index);
    }

    /** The name of a facility or a coach; an inactive coach is not in the list. */
    private static String nameOf(Map<Long, String> names, long id) {
        return names.getOrDefault(id, "-");
    }

    private static LocalDate mondayOf(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
