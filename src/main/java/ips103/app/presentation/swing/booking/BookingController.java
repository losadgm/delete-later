package ips103.app.presentation.swing.booking;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import ips103.app.AppProperties;
import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.validation.booking.Stretch;
import ips103.app.domain.value.BookingCriteria;
import ips103.app.domain.value.Page;
import ips103.app.service.booking.BookingService.BookingSummary;
import ips103.app.domain.validation.ValidationError;
import ips103.app.presentation.swing.CrashDialog;
import javax.swing.JOptionPane;
import ips103.app.presentation.swing.core.ErrorTexts;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;

/**
 * Controller of the bookings window: loads what the member can book and their
 * bookings, and books, cancels or changes them in the member's name.
 */
public final class BookingController {
    private static final String ATTENDEE = "attendees[";

    private final CompositionRoot root;
    private final BookingViewModel model;
    private final BookingView view;

    /**
     * Creates the controller and wires the window to it.
     *
     * @param root  composition root of the application.
     * @param model state of the window, of the member it was opened for.
     * @param view  window to control.
     */
    public BookingController(CompositionRoot root, BookingViewModel model, BookingView view) {
        assert root != null && model != null && view != null : "the dependencies cannot be null";
        this.root = root;
        this.model = model;
        this.view = view;
        model.addListener(view::render);
        view.setBookAction(this::book);
        view.setDayChangeAction(this::refreshAvailability);
        view.setAttendeesChangeAction(this::refreshAvailability);
        view.setCriteriaAction(this::filter);
        view.setPageAction(this::loadBookings);
        // A purchase in another window can change the balance and attendee choices.
        view.setAvailabilityRefreshAction(() -> { if (refreshBalances()) refreshAvailability(); });
        view.setBookingsRefreshAction(() -> { if (refreshBalances()) loadBookings(model.pageNumber()); });
        wireChanges();
        reload();
    }

    /**
     * Opens the bookings window of the member signed in. If the session may not
     * book or is not a member, no window opens: the reason is shown instead.
     *
     * @param chain chain of views the window belongs to.
     * @param root  composition root of the application.
     * @return the window that was opened, or {@code Optional.empty()} if none could.
     */
    public static Optional<BookingView> open(ViewChain chain, CompositionRoot root) {
        assert chain != null && root != null : "the chain and the root cannot be null";
        Optional<Long> memberId = root.session.memberId();
        if (root.session.user().isEmpty() || memberId.isEmpty() || !root.authorization.has(Permission.BOOK_FACILITY)
                || !activeMembership(root, memberId.get())) {
            String reason = root.session.user().isEmpty() ? Messages.text("denied.NO_SESSION")
                    : Messages.text("booking.noActiveMembership");
            chain.current().ifPresent(parent -> JOptionPane.showMessageDialog(parent, reason,
                    Messages.text("window.title.bookings"), JOptionPane.WARNING_MESSAGE));
            return Optional.empty();
        }
        BookingViewModel model = new BookingViewModel(memberId.get(), AppProperties.getInt("bookings.pagesize"));
        BookingView view = new BookingView(chain, model, root.clock);
        new BookingController(root, model, view);
        chain.attach(view, view::retranslate);
        view.openMaximized();
        return Optional.of(view);
    }

    /**
     * Opens the bookings window with a facility, a day and an hour already in the
     * form, as another window proposes them.
     *
     * @param chain      chain of views the window belongs to.
     * @param root       composition root of the application.
     * @param facilityId the facility to book.
     * @param day        the day proposed.
     * @param start      the hour proposed, on the hour.
     * @return the window that was opened, or {@code Optional.empty()} if none could.
     */
    public static Optional<BookingView> open(ViewChain chain, CompositionRoot root, long facilityId, LocalDate day,
            LocalTime start) {
        Optional<BookingView> view = open(chain, root);
        view.ifPresent(opened -> opened.preselect(facilityId, day, start));
        return view;
    }

    /** Whether the member signed in has an active membership; false if it cannot be read. */
    private static boolean activeMembership(CompositionRoot root, long memberId) {
        try {
            return root.bookings.hasActiveMembership(memberId);
        } catch (BusinessException error) {
            return false;
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
            return false;
        }
    }

    /**
     * Offers to cancel a booking and to change who attends it, each one only while
     * the session may: a use case switched off shows no button. It is the only place
     * the window knows these changes: removing them means removing this call.
     */
    private void wireChanges() {
        if (root.authorization.has(Permission.CANCEL_BOOKING))
            view.setCancelAction(this::cancel);
        if (root.authorization.has(Permission.CHANGE_ATTENDEES)) {
            view.setChangeAttendeesAction(this::changeAttendees);
            view.setSaveAttendeesAction(this::saveAttendees);
        }
    }

    /** Loads the facilities, the members, the balance and the bookings of the member. */
    private void reload() {
        try {
            model.setData(root.bookings.listFacilities(), root.bookings.listMembers(),
                    root.bookings.usesLeft(model.memberId()));
            loadBookings(model.pageNumber());
            refreshAvailability();
        } catch (BusinessException error) {
            view.showError(ErrorTexts.of(error));
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
        }
    }

    private boolean refreshBalances() {
        try {
            model.setData(root.bookings.listFacilities(), root.bookings.listMembers(),
                    root.bookings.usesLeft(model.memberId()));
            return true;
        } catch (BusinessException error) {
            view.showError(ErrorTexts.of(error));
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
        }
        return false;
    }

    /**
     * Filters and sorts the bookings of the member anew, from the first page.
     *
     * @param criteria the filter and the sort chosen.
     */
    private void filter(BookingCriteria criteria) {
        model.setCriteria(criteria);
        loadBookings(0);
    }

    /**
     * Loads a page of the bookings of the member with the criteria of the window. A
     * page left empty, because its last booking no longer matches, gives way to the
     * one before.
     *
     * @param page the page to show, from 0.
     */
    private void loadBookings(int page) {
        try {
            Page<BookingSummary> found = root.bookings.pageOfMyBookings(model.memberId(), model.criteria(), page,
                    model.pageSize());
            if (found.getContent().isEmpty() && page > 0) {
                loadBookings(page - 1);
                return;
            }
            model.setBookings(found);
        } catch (BusinessException error) {
            view.showError(ErrorTexts.of(error));
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
        }
    }

    /**
     * Shows a booking just made or changed: the list goes to the page where it falls
     * with the sort of the window, and its card glows. When a filter hides it, the
     * filters are cleared, keeping the sort, so it can be seen.
     *
     * @param bookingId the booking to show.
     */
    private void goToBooking(long bookingId) {
        try {
            Optional<Integer> page = root.bookings.pageOfMyBooking(model.memberId(), model.criteria(), bookingId,
                    model.pageSize());
            if (page.isEmpty()) {
                model.setCriteria(view.clearFilters());
                page = root.bookings.pageOfMyBooking(model.memberId(), model.criteria(), bookingId,
                        model.pageSize());
            }
            loadBookings(page.orElse(0));
            view.showMade(bookingId);
        } catch (BusinessException error) {
            view.showError(ErrorTexts.of(error));
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
        }
    }

    /** Loads which facilities the member can book on the chosen day, hour by hour. */
    private void refreshAvailability() {
        try {
            // The other members chosen limit the booking too, so the day is drawn for
            // the whole group.
            List<Long> group = model.attendees(view.chosenAttendees());
            // A booking whose attendees change does not stand in its own way.
            Optional<Long> editing = view.editing().map(BookingSummary::id);
            model.setAvailability(root.bookings.availability(model.memberId(), view.day(), view.kind(), group,
                    editing));
            // When the timeline looks at another day, the day of the form is loaded
            // too, so the form can still say whether what it holds can be booked.
            LocalDate formDay = view.formDay();
            model.setFormAvailability(formDay == null || formDay.equals(view.day()) ? List.of()
                    : root.bookings.availability(model.memberId(), formDay, view.kind(), group, editing));
        } catch (BusinessException error) {
            view.showError(ErrorTexts.of(error));
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
        }
    }

    /**
     * Books the facility with the data of the form. A form with a field missing is
     * refused with the rule of that field: the window does not offer it, but nothing
     * else stops it from arriving here.
     */
    private void book() {
        Optional<Facility> facility = view.facility();
        List<Stretch> slots = view.slots();
        List<String> missing = new ArrayList<>();
        if (facility.isEmpty())
            missing.add(Messages.text("validation.booking.facility.required"));
        if (slots.isEmpty())
            missing.add(Messages.text("validation.booking.time.required"));
        if (!missing.isEmpty()) {
            view.showRules(missing);
            return;
        }
        List<Long> attendees = model.attendees(view.chosenAttendees());
        try {
            if (!refreshBalances()) return;
            // The rules come first: a booking that cannot be made says why, and only
            // one that can is offered for confirmation.
            root.bookings.check(model.memberId(), facility.get().getId(), view.kind(), slots, attendees);
            // Booking is a real change, made at once and paid with uses: the member
            // confirms it first, seeing what it costs. The confirmation can still
            // change who attends a group, and what it ends with is what is booked.
            Optional<List<String>> others = view.confirmBook(facility.get(), slots);
            if (others.isEmpty())
                return;
            view.setChosenAttendees(others.get());
            attendees = model.attendees(others.get());
            view.clearRules();
            Booking made = root.bookings.book(model.memberId(), facility.get().getId(), view.kind(), slots,
                    attendees);
            view.clearForm();
            model.setData(root.bookings.listFacilities(), root.bookings.listMembers(),
                    root.bookings.usesLeft(model.memberId()));
            refreshAvailability();
            goToBooking(made.getId());
        } catch (AccessDeniedException denied) {
            view.showError(ErrorTexts.denied(denied));
        } catch (BusinessException error) {
            view.showRules(rules(error, attendees));
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
        }
    }

    /** Cancels a booking the member made, after asking. */
    private void cancel(BookingSummary booking) {
        if (!view.confirmCancel(booking))
            return;
        // A booking cancelled while its attendees change leaves nothing to change.
        if (view.editing().filter(edited -> edited.id() == booking.id()).isPresent())
            view.stopEditing();
        change(() -> root.bookingChanges.cancel(model.memberId(), booking.id(), booking.version()),
                booking.attendeeIds());
    }

    /** Changes who attends a group booking in the form, with the timeline to help. */
    private void changeAttendees(BookingSummary booking) {
        view.startEditing(booking);
    }

    /**
     * Saves the attendees of the booking being changed in the form, once the member
     * confirms who joins and who leaves.
     *
     * @param booking the booking whose attendees change.
     */
    private void saveAttendees(BookingSummary booking) {
        if (!refreshBalances()) return;
        List<Long> attendees = model.attendees(view.chosenAttendees());
        // Nothing to save when who attends is the same: the change ends without asking.
        if (BookingViewModel.sameAttendees(booking, attendees)) {
            view.stopEditing();
            return;
        }
        if (!view.confirmAttendees(booking, attendees))
            return;
        try {
            view.clearRules();
            root.bookingChanges.changeAttendees(model.memberId(), booking.id(), booking.version(), attendees);
            view.stopEditing();
            reload();
            goToBooking(booking.id());
        } catch (AccessDeniedException denied) {
            view.showError(ErrorTexts.denied(denied));
        } catch (BusinessException error) {
            view.showRules(rules(error, attendees));
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
        }
    }

    private void change(Change change, List<Long> attendees) {
        try {
            change.run();
            reload();
        } catch (BusinessException error) {
            view.showError(String.join("\n", rules(error, attendees)));
            reload();
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
        }
    }

    /**
     * The texts of the rules a booking broke. A rule about an attendee names them,
     * so the member knows who cannot attend.
     */
    private List<String> rules(BusinessException error, List<Long> attendees) {
        if (error instanceof AccessDeniedException || error.validation().isEmpty())
            return List.of(ErrorTexts.of(error));
        List<String> texts = new ArrayList<>();
        for (ValidationError rule : error.validation().get().errors()) {
            String text = Messages.text("validation." + rule.code());
            texts.add(attendeeOf(rule, attendees).map(id -> model.nameOf(id) + ": " + text).orElse(text));
        }
        // A rule broken by two hours reads once.
        return texts.stream().distinct().toList();
    }

    private static Optional<Long> attendeeOf(ValidationError rule, List<Long> attendees) {
        if (!rule.property().startsWith(ATTENDEE))
            return Optional.empty();
        int index = Integer.parseInt(rule.property().substring(ATTENDEE.length(), rule.property().length() - 1));
        return index >= 0 && index < attendees.size() ? Optional.of(attendees.get(index)) : Optional.empty();
    }

    /** A change to a booking. */
    @FunctionalInterface
    private interface Change {
        Booking run() throws BusinessException;
    }
}
