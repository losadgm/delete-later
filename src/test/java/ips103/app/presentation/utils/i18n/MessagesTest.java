package ips103.app.presentation.utils.i18n;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.DemoScenario;
import ips103.app.domain.entity.User;
import ips103.app.domain.value.BookingKind;
import ips103.app.domain.value.BookingStatus;
import ips103.app.domain.value.FacilityOccupancy;
import ips103.app.domain.value.FacilityType;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.domain.value.LegalBasis;
import ips103.app.domain.value.MemberCategory;
import ips103.app.domain.value.PersonalDataRequestStatus;
import ips103.app.domain.value.PersonalDataRight;
import ips103.app.domain.value.ProcessingActivity;
import ips103.app.domain.value.SecurityMeasure;
import ips103.app.domain.value.TicketCommentType;
import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.value.TicketType;
import ips103.app.presentation.swing.facilitymap.TicketInvolvement;
import ips103.app.presentation.swing.facilitymap.layout.ClubMapException;
import ips103.app.presentation.swing.personaldata.PrivacyNotice;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.personaldata.PersonalDataService;

/**
 * Unit tests of the texts of the application.
 */
class MessagesTest {
    private static final Locale SPANISH = Locale.forLanguageTag("es");
    /**
     * Codes of the broken rules of the domain, which the bundles must translate.
     */
    private static final List<String> CODES = List.of(
            "personaldata.erase.activeEmployee",
            "personaldata.erase.confirmation",
            "personaldata.erase.erased",
            "personaldata.erase.alreadyRequested",
            "personaldata.request.resolved",
            "personaldata.request.notFound",
            "personaldata.person.notFound",
            "personaldata.name.required",
            "personaldata.surname.required",
            "personaldata.email.invalid",
            "personaldata.email.taken",
            "personaldata.addressLine1.required",
            "personaldata.nif.invalid",
            "personaldata.nif.taken",
            "personaldata.nif.alreadyRequested",
            "employee.nif.required",
            "employee.nif.invalid",
            "employee.nif.duplicated",
            "employee.name.required",
            "employee.surname.required",
            "employee.email.required",
            "employee.email.invalid",
            "employee.addressLine1.required",
            "employee.active.alreadyInactive",
            "schedule.workdayType.required",
            "schedule.periods.required",
            "schedule.workedDays.count",
            "schedule.days.sunday",
            "schedule.days.repeated",
            "schedule.hours.perDay",
            "workPeriod.day.required",
            "workPeriod.time.required",
            "workPeriod.time.order",
            "workPeriod.time.tooEarly",
            "workPeriod.time.tooLate",
            "booking.facility.required",
            "booking.facility.missing",
            "booking.booker.required",
            "booking.time.required",
            "booking.time.sameDay",
            "booking.time.closed",
            "booking.time.closedDay",
            "booking.facility.unstaffed",
            "booking.time.past",
            "booking.time.tooFar",
            "booking.facility.taken",
            "booking.time.length",
            "booking.time.onTheHour",
            "booking.slots.tooMany",
            "booking.slots.repeated", "booking.slots.together",
            "booking.facility.inUse",
            "booking.facility.full",
            "booking.attendees.capacity",
            "booking.attendees.repeated",
            "booking.attendees.withoutBooker",
            "booking.attendees.individual",
            "booking.attendees.group",
            "booking.attendee.missing",
            "booking.attendee.inactive",
            "booking.attendee.noUses",
            "booking.attendee.tooClose",
            "booking.attendee.notFindable",
            "booking.cancelled",
            "booking.change.tooLate",
            "booking.done",
            "booking.missing",
            "booking.notBooker",
            "booking.changed",
            "booking.notGroup",
            "courseEnrollment.member.notFound",
            "courseEnrollment.member.inactive",
            "courseEnrollment.course.notFound",
            "courseEnrollment.course.ended",
            "courseEnrollment.course.full",
            "courseEnrollment.course.hasPlaces",
            "courseEnrollment.alreadyEnrolled",
            "courseEnrollment.waiting",
            "courseEnrollment.notEnrolled",
            "pass.member.required",
            "pass.size.invalid",
            "pass.uses.range",
            "dashboard.range.order",
            "dashboard.range.tooLong",
            "workPeriod.time.tooLate",
            "timeRange.required",
            "timeRange.order");

    @BeforeEach
    @AfterEach
    void backToEnglish() {
        Messages.setLocale(Locale.ENGLISH);
    }

    @Test
    void startsInEnglish() {
        assertEquals(Locale.ENGLISH, Messages.locale());
        assertEquals("Add employee", Messages.text("window.title.add"));
        assertEquals("Apply", Messages.text("button.apply"));
        assertEquals("Monday", Messages.text("day.monday"));
    }

    @Test
    void translatesTheTextsToSpanish() {
        Messages.setLocale(SPANISH);

        assertEquals("Añadir nuevo empleado", Messages.text("window.title.add"));
        assertEquals("Aplicar", Messages.text("button.apply"));
        assertEquals("Miércoles", Messages.text("day.wednesday"));
    }

    @Test
    void fillsInTheParametersOfAText() {
        assertEquals("(8 h/day)", Messages.format("workday.hours", 8));
        assertEquals("The period must last 8 h",
                Messages.format("period.mustLast", Messages.format("period.hours", 8)));
        assertEquals("(8 h/día)", spanish("workday.hours", 8));
    }

    @Test
    void keepsTheDefaultTextOfAMissingKey() {
        assertEquals("validation.unknown", Messages.text("validation.unknown"));
        assertEquals("Broken rule", Messages.text("validation.unknown", "Broken rule"));
    }

    @Test
    void translatesTheBrokenRules() {
        assertEquals("The employee 'nif' is required", Messages.text("validation.employee.nif.required"));

        Messages.setLocale(SPANISH);

        assertEquals("El 'nif' del empleado es obligatorio", Messages.text("validation.employee.nif.required"));
    }

    @Test
    void everyBrokenRuleOfTheDomainHasATextInBothLanguages() {
        for (String code : CODES) {
            assertNotEquals("validation." + code, Messages.text("validation." + code), "missing rule: " + code);
            Messages.setLocale(SPANISH);
            assertNotEquals("validation." + code, Messages.text("validation." + code), "missing Spanish rule: " + code);
            Messages.setLocale(Locale.ENGLISH);
        }
    }

    @Test
    void everyValueOfAnEnumOnScreenHasATextInBothLanguages() {
        List<String> keys = Stream.of(
                prefixed("ticket.status.", TicketStatus.values()),
                prefixed("ticket.type.", TicketType.values()),
                prefixed("facility.type.", FacilityType.values()),
                prefixed("facility.occupancy.", FacilityOccupancy.values()),
                prefixed("map.error.", ClubMapException.Problem.values()),
                prefixed("demo.scenario.", DemoScenario.values()),
                prefixed("map.details.involvement.", TicketInvolvement.values()),
                prefixed("demo.scenario.hint.", DemoScenario.values()),
                prefixed("ticket.comment.kind.", TicketCommentType.values()),
                prefixed("requests.status.", LeaveRequestStatus.values()),
                prefixed("booking.kind.", BookingKind.values()),
                // What each kind of booking means for the facility, wherever the window says it.
                prefixed("booking.kind.hint.", BookingKind.values()),
                prefixed("booking.confirm.kind.", BookingKind.values()),
                prefixed("booking.confirm.attendees.", BookingKind.values()),
                prefixed("booking.status.", BookingStatus.values()),
                prefixed("role.", User.Role.values()),
                prefixed("personaldata.right.", PersonalDataRight.values()),
                prefixed("personaldata.request.status.", PersonalDataRequestStatus.values()),
                prefixed("privacy.notice.", PrivacyNotice.Audience.values()),
                prefixed("personaldata.category.", MemberCategory.values()),
                prefixed("personaldata.ticket.involvement.", PersonalDataService.Involvement.values()),
                prefixed("processing.activity.", ProcessingActivity.values()),
                prefixed("processing.data.", ProcessingActivity.values()),
                prefixed("processing.purpose.", ProcessingActivity.values()),
                prefixed("processing.recipients.", ProcessingActivity.values()),
                prefixed("processing.retention.", ProcessingActivity.values()),
                prefixed("processing.measure.", SecurityMeasure.values()),
                Arrays.stream(SecurityMeasure.values()).map(measure -> "processing.measure." + measure.name() + ".detail"),
                prefixed("processing.basis.", LegalBasis.values()),
                prefixed("denied.", AccessDeniedException.Reason.values()),
                // The timetable names the days in lower case, Monday to Saturday.
                Stream.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
                        DayOfWeek.FRIDAY, DayOfWeek.SATURDAY)
                        .map(day -> "day." + day.name().toLowerCase(Locale.ENGLISH)))
                .flatMap(stream -> stream).toList();
        Set<String> english = keys(Locale.ENGLISH);
        Set<String> spanish = keys(SPANISH);

        assertEquals(List.of(), keys.stream().filter(key -> !english.contains(key)).toList(), "missing in English");
        assertEquals(List.of(), keys.stream().filter(key -> !spanish.contains(key)).toList(), "missing in Spanish");
    }

    private static Stream<String> prefixed(String prefix, Enum<?>[] values) {
        return Arrays.stream(values).map(value -> prefix + value.name());
    }

    @Test
    void countsTheTicketsOfTheList() {
        assertEquals("5 tickets", Messages.format("ticket.list.count", 5));
        assertEquals("2 of 5 tickets", Messages.format("ticket.list.countFiltered", 2, 5));
        assertEquals("0 tickets", spanish("ticket.list.count", 0));
    }

    @Test
    void everyFacilityOfTheInitialDataHasANameInBothLanguages() throws java.io.IOException {
        String data = new String(MessagesTest.class.getResourceAsStream("/data.sql").readAllBytes(),
                java.nio.charset.StandardCharsets.UTF_8);
        java.util.regex.Matcher names = java.util.regex.Pattern
                .compile("insert or ignore into Facilities\\(code, name, type\\) values \\('[^']+', '([^']+)'").matcher(data);
        List<String> keys = new java.util.ArrayList<>();
        while (names.find())
            keys.add(FacilityNames.keyOf(names.group(1)));
        Set<String> english = keys(Locale.ENGLISH);
        Set<String> spanish = keys(SPANISH);

        assertEquals(4, keys.size(), "the facilities of the initial data");
        assertEquals(List.of(), keys.stream().filter(key -> !english.contains(key)).toList(), "missing in English");
        assertEquals(List.of(), keys.stream().filter(key -> !spanish.contains(key)).toList(), "missing in Spanish");
    }

    @Test
    void aFacilityWithoutATextKeepsTheNameItWasStoredWith() {
        assertEquals("facility.swimmingPool", FacilityNames.keyOf("Swimming pool"));
        assertEquals("Hall 7B", FacilityNames.of("Hall 7B"));
    }

    @Test
    void bothBundlesHaveTheSameKeys() {
        Set<String> english = keys(Locale.ENGLISH);
        Set<String> spanish = keys(SPANISH);

        assertFalse(english.isEmpty());
        assertEquals(List.of(), english.stream().filter(key -> !spanish.contains(key)).sorted().toList(),
                "missing in Spanish");
        assertEquals(List.of(), spanish.stream().filter(key -> !english.contains(key)).sorted().toList(),
                "missing in English");
    }

    private static String spanish(String key, Object... args) {
        Messages.setLocale(SPANISH);
        return Messages.format(key, args);
    }

    /**
     * The keys written in the file of a language. A bundle would also answer with
     * the keys of its parent, so a key missing in Spanish would seem present.
     */
    private static Set<String> keys(Locale locale) {
        String file = locale.equals(Locale.ENGLISH) ? "/i18n/messages.properties"
                : "/i18n/messages_" + locale.getLanguage() + ".properties";
        Properties properties = new Properties();
        try (InputStream input = MessagesTest.class.getResourceAsStream(file)) {
            assertNotNull(input, "missing bundle " + file);
            properties.load(new InputStreamReader(input, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return properties.stringPropertyNames();
    }
}
