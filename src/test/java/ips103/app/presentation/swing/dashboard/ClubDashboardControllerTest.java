package ips103.app.presentation.swing.dashboard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Pass;
import ips103.app.domain.entity.Ticket;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.value.FacilityType;
import ips103.app.domain.value.ReportingPeriod.Kind;
import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.value.TicketType;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.dashboard.Trend.Tone;
import ips103.app.presentation.swing.ticket.TicketTexts;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.auth.session.Principal;

/** The dashboard over the in-memory adapter, without opening a window. */
class ClubDashboardControllerTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 16);
    private static final long ADMIN = 1;

    private InMemoryUnitOfWork work;
    private CompositionRoot root;
    private long gym;

    @BeforeEach
    void setUp() {
        work = new InMemoryUnitOfWork();
        root = new CompositionRoot(new InMemoryCommandExecutor(work));
        root.clock.set(TODAY.atTime(10, 0), ZoneId.systemDefault());
        long team = work.forWorkTeams().create("Team gym");
        gym = work.forFacilities().add(new Facility(0, 0, "Gym", team, 10, "gym", FacilityType.GYM)).getId();
        root.session.login(Principal.fromEmployee(new User(ADMIN, 1, 0, "admin", Role.ADMIN), ADMIN));
    }

    @AfterEach
    void resetLanguage() throws Exception {
        SwingUtilities.invokeAndWait(() -> Messages.setLocale(Locale.ENGLISH));
    }

    @Test
    void measuresTheMonthOfTodayWhenItOpens() throws Exception {
        work.forPasses().save(new Pass(0, 0, 7, 10, 10, TODAY.withDayOfMonth(1), null, null, gym));
        work.forPasses().save(new Pass(0, 0, 8, 15, 15, TODAY.withDayOfMonth(1).minusDays(1), null, null, gym));

        SwingUtilities.invokeAndWait(() -> {
            ClubDashboardPanel panel = refreshed();

            assertEquals(Kind.MONTH, panel.kind());
            assertEquals(LocalDate.of(2026, 11, 1), panel.from());
            assertEquals(LocalDate.of(2026, 11, 30), panel.to());
            assertEquals("1", figures(panel).get(0), "the pass of October is not counted");
            assertEquals("€9.00", figures(panel).get(1), "the price of a bundle of 10");
        });
    }

    @Test
    void movesAWeekAMonthOrAYearWithItsArrowsAndReadsItAtOnce() throws Exception {
        work.forPasses().save(new Pass(0, 0, 7, 10, 10, LocalDate.of(2026, 10, 20), null, null, gym));

        SwingUtilities.invokeAndWait(() -> {
            ClubDashboardPanel panel = refreshed();
            assertEquals("0", figures(panel).get(0));

            panel.picker().previousButton().doClick();

            assertEquals(LocalDate.of(2026, 10, 1), panel.from());
            assertEquals("1", figures(panel).get(0), "October is read as soon as it is chosen");
            assertTrue(panel.picker().nextButton().isEnabled());

            panel.picker().nextButton().doClick();
            assertFalse(panel.picker().nextButton().isEnabled(), "December has not started");
        });
    }

    @Test
    void choosesTheWeekOrTheYearOfTheDaysShown() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            ClubDashboardPanel panel = refreshed();

            panel.picker().tab(Kind.WEEK).doClick();
            assertEquals(LocalDate.of(2026, 11, 16), panel.from(), "the week of today, from Monday");
            assertEquals(LocalDate.of(2026, 11, 22), panel.to());

            panel.picker().tab(Kind.YEAR).doClick();
            assertEquals(LocalDate.of(2026, 1, 1), panel.from());
            assertEquals(LocalDate.of(2026, 12, 31), panel.to());
        });
    }

    @Test
    void comparesEachFigureWithTheMonthBefore() throws Exception {
        work.forPasses().save(new Pass(0, 0, 7, 10, 10, LocalDate.of(2026, 10, 20), null, null, gym));
        work.forPasses().save(new Pass(0, 0, 8, 10, 10, LocalDate.of(2026, 11, 2), null, null, gym));
        work.forPasses().save(new Pass(0, 0, 9, 5, 5, LocalDate.of(2026, 11, 3), null, null, gym));
        ticket(ADMIN, TicketStatus.OPEN);

        SwingUtilities.invokeAndWait(() -> {
            List<Tile> tiles = refreshed().tiles();

            assertEquals(Optional.of("+100%"), tiles.get(0).change(), "two passes against one");
            assertEquals(Tone.SUCCESS, tiles.get(0).changeTone());
            assertEquals(Optional.of("+56%"), tiles.get(1).change(), "€14.00 against €9.00");
            assertEquals(Optional.of("No change"), tiles.get(2).change(), "nothing booked in either month");
            assertEquals(Optional.of("+1"), tiles.get(4).change(), "one ticket opened, none the month before");
            assertEquals(Tone.WARNING, tiles.get(4).changeTone(), "more tickets is worse");
        });
    }

    @Test
    void drawsOnlyTheTypesOfFacilityChosen() throws Exception {
        long pool = work.forFacilities().add(new Facility(0, 0, "Pool", work.forWorkTeams().create("Team pool"), 25,
                "pool", FacilityType.POOL)).getId();
        work.forPasses().save(new Pass(0, 0, 7, 10, 10, TODAY, null, null, gym));
        work.forPasses().save(new Pass(0, 0, 8, 5, 5, TODAY, null, null, pool));

        SwingUtilities.invokeAndWait(() -> {
            ClubDashboardPanel panel = refreshed();
            assertEquals(900 + 500, revenueOf(panel));
            assertEquals(List.of("Gym", "Pool"), panel.useMeters().stream().map(MeterBars.Meter::label).toList());

            panel.filters().typeBox(FacilityType.POOL).doClick();

            assertEquals(900, revenueOf(panel), "the pool is left out");
            assertEquals(List.of("Gym"), panel.useMeters().stream().map(MeterBars.Meter::label).toList());
            assertEquals("2", figures(panel).get(0), "the tiles keep the whole club");

            panel.filters().typeBox(FacilityType.GYM).doClick();
            panel.filters().typeBox(FacilityType.COURT).doClick();
            panel.filters().typeBox(FacilityType.FIELD).doClick();
            panel.filters().typeBox(FacilityType.OTHER).doClick();
            assertTrue(panel.filters().typeBox(FacilityType.OTHER).isSelected(), "one type is always chosen");
        });
    }

    @Test
    void drawsThePeriodBeforeWhenAskedAndCountsPassesInsteadOfMoney() throws Exception {
        work.forPasses().save(new Pass(0, 0, 7, 10, 10, LocalDate.of(2026, 10, 1), null, null, gym));
        work.forPasses().save(new Pass(0, 0, 8, 5, 5, LocalDate.of(2026, 11, 1), null, null, gym));

        SwingUtilities.invokeAndWait(() -> {
            ClubDashboardPanel panel = refreshed();
            assertTrue(panel.salesBars().get(0).before().isEmpty(), "nothing is compared at first");

            panel.filters().compareBox().doClick();

            BarChart.Bar first = panel.salesBars().get(0);
            assertEquals(500, first.value());
            assertEquals(OptionalDouble.of(900), first.before(), "the first of November beside the first of October");
            assertTrue(panel.useMeters().get(0).before().isPresent());

            panel.measureButton(SalesMeasure.PASSES).doClick();
            assertEquals(1, panel.salesBars().get(0).value());
            assertEquals(OptionalDouble.of(1), panel.salesBars().get(0).before());
        });
    }

    @Test
    void opensOnlyThePendingTicketsThePersonTakesPartIn() throws Exception {
        long mine = ticket(ADMIN, TicketStatus.OPEN);
        long theirs = ticket(99, TicketStatus.OPEN);
        ticket(ADMIN, TicketStatus.CLOSED);

        SwingUtilities.invokeAndWait(() -> {
            ClubDashboardPanel panel = refreshed();
            List<String> openable = tooltipsOfTicket(panel, mine);
            List<String> other = tooltipsOfTicket(panel, theirs);

            assertTrue(openable.contains(Messages.text("map.details.openTicket")), openable.toString());
            assertTrue(other.contains(Messages.text("map.details.notYours")), other.toString());
            String yours = Messages.text("map.details.involvement.OPENED");
            assertTrue(textsInCardOf(panel, mine).contains(yours), "the ticket says it is yours");
            assertFalse(textsInCardOf(panel, theirs).contains(yours));
            assertEquals("2", figures(panel).get(5), "two tickets unresolved");
        });
    }

    @Test
    void saysWhyARangeCannotBeMeasured() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            ClubDashboardPanel panel = refreshed();
            panel.setRange(TODAY, TODAY.minusDays(1));
            panel.showButton().doClick();

            assertEquals(Optional.of(Messages.text("validation.dashboard.range.order")), panel.errorShown());

            panel.setRange(TODAY.minusDays(1), TODAY);
            panel.showButton().doClick();
            assertEquals(Optional.empty(), panel.errorShown(), "a valid range clears the error");
        });
    }

    private static double revenueOf(ClubDashboardPanel panel) {
        return panel.salesBars().stream().mapToDouble(BarChart.Bar::value).sum();
    }

    private static <T> List<T> components(Container root, Class<T> type) {
        List<T> found = new ArrayList<>();
        for (Component child : root.getComponents()) {
            if (type.isInstance(child))
                found.add(type.cast(child));
            if (child instanceof Container container)
                found.addAll(components(container, type));
        }
        return found;
    }

    private ClubDashboardPanel refreshed() {
        ClubDashboardPanel panel = new ClubDashboardPanel(root.clock);
        new ClubDashboardController(new ViewChain(), root, panel).refresh();
        return panel;
    }

    private long ticket(long authorId, TicketStatus status) {
        LocalDateTime opened = TODAY.atTime(8, 0).minusDays(work.forTickets().count());
        Ticket ticket = new Ticket(0, 0, gym, TicketType.INSTALLATIONS, "The door sticks.", status, authorId,
                status == TicketStatus.OPEN ? null : authorId, opened.toLocalDate(), opened, opened);
        return work.forTickets().save(ticket).getId();
    }

    private static List<String> figures(ClubDashboardPanel panel) {
        return panel.tiles().stream().map(Tile::figure).toList();
    }

    /** The tooltips inside the card of a ticket, found by its reference. */
    private static List<String> tooltipsOfTicket(Container panel, long ticketId) {
        String reference = TicketTexts.reference(ticketId) + " ";
        return components(panel).stream().filter(JLabel.class::isInstance).map(JLabel.class::cast)
                .filter(label -> label.getText() != null && label.getText().startsWith(reference))
                .map(JLabel::getToolTipText).toList();
    }

    /** The texts of the row that holds the reference of a ticket, its chips included. */
    private static List<String> textsInCardOf(Container panel, long ticketId) {
        String reference = TicketTexts.reference(ticketId) + " ";
        JLabel label = components(panel, JLabel.class).stream()
                .filter(each -> each.getText() != null && each.getText().startsWith(reference)).findFirst()
                .orElseThrow();
        return components(label.getParent(), JLabel.class).stream().map(JLabel::getText).toList();
    }

    private static List<Component> components(Container container) {
        List<Component> result = new ArrayList<>();
        for (Component component : container.getComponents()) {
            result.add(component);
            if (component instanceof Container child)
                result.addAll(components(child));
        }
        return result;
    }
}
