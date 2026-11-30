package ips103.app.presentation.swing.course;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.format.TextStyle;
import java.util.Currency;
import java.util.stream.Collectors;

import ips103.app.domain.value.MemberCourseSummary;
import ips103.app.presentation.utils.i18n.Messages;

/** Formatting of dates, schedules, fees and participation in the current language. */
final class MemberCourseTexts {
    private MemberCourseTexts() { }

    static String date(LocalDate date) {
        return date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Messages.locale()));
    }

    static String money(long cents) {
        var format = NumberFormat.getCurrencyInstance(Messages.locale());
        format.setCurrency(Currency.getInstance("EUR"));
        return format.format(BigDecimal.valueOf(cents, 2));
    }

    static String schedule(MemberCourseSummary course) {
        String days = course.days().stream().sorted()
                .map(day -> day.getDisplayName(TextStyle.FULL, Messages.locale())).collect(Collectors.joining(", "));
        var time = DateTimeFormatter.ofPattern("HH:mm", Messages.locale());
        return Messages.format("memberCourses.schedule", days, course.sessionStart().format(time),
                course.sessionStart().plusHours(course.sessionHours()).format(time));
    }

    static String status(MemberCourseSummary course) {
        return switch (course.participation()) {
            case ENROLLED -> Messages.text("memberCourses.enrolled");
            case WAITING -> Messages.format("memberCourses.waiting", course.waitingPosition().orElseThrow());
            case NONE -> course.freePlaces() == 0 ? Messages.text("memberCourses.full")
                    : Messages.format("memberCourses.spots", course.freePlaces());
        };
    }
}
