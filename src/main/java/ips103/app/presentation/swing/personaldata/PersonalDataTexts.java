package ips103.app.presentation.swing.personaldata;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Currency;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.entity.Pass;
import ips103.app.domain.entity.PassPurchase;
import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.entity.Receipt;
import ips103.app.domain.entity.WorkPeriod;
import ips103.app.domain.value.MemberCourse;
import ips103.app.domain.value.PassPaymentMethod;
import ips103.app.presentation.utils.i18n.FacilityNames;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.personaldata.PersonalDataService.CoachedCourse;
import ips103.app.service.personaldata.PersonalDataService.HeldBooking;
import ips103.app.service.personaldata.PersonalDataService.HeldChange;
import ips103.app.service.personaldata.PersonalDataService.HeldComment;
import ips103.app.service.personaldata.PersonalDataService.HeldMeasurement;
import ips103.app.service.personaldata.PersonalDataService.HeldTicket;
import ips103.app.service.personaldata.PersonalDataService.WaitingCourse;

/**
 * Texts of the data of a person, in the language in use.
 */
final class PersonalDataTexts {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private PersonalDataTexts() {
    }

    /**
     * @param person a person.
     * @return both lines of their address, the second one only when there is one.
     */
    static String address(Person person) {
        return person.getAddressLine2().isBlank() ? person.getAddressLine1()
                : person.getAddressLine1() + ", " + person.getAddressLine2();
    }

    /**
     * @param cents an amount, in cents.
     * @return the amount in euros.
     */
    static String money(long cents) {
        NumberFormat money = NumberFormat.getCurrencyInstance(Messages.locale());
        money.setCurrency(Currency.getInstance("EUR"));
        return money.format(BigDecimal.valueOf(cents, 2));
    }

    /**
     * @param day a day.
     * @return the day, as the windows write it.
     */
    static String date(LocalDate day) {
        return DATE.format(day);
    }

    /**
     * @param pass a pass.
     * @return its uses, the day it was bought and the uses left.
     */
    static String pass(Pass pass) {
        return Messages.format("personaldata.pass", pass.getUsesBought(), date(pass.getPurchasedOn()),
                pass.getUsesLeft());
    }

    /**
     * @param booking a booking.
     * @return its facility, its day and its hours.
     */
    static String booking(HeldBooking booking) {
        return Messages.format("personaldata.booking", FacilityNames.of(booking.facility()),
                date(booking.start().toLocalDate()), TIME.format(booking.start()), TIME.format(booking.end()));
    }

    /**
     * @param course a course enrolled in.
     * @return its name and its dates.
     */
    static String course(MemberCourse course) {
        return Messages.format("personaldata.course", course.course(), date(course.startDate()),
                date(course.endDate()));
    }

    /**
     * @param receipt a receipt.
     * @return its number, what it charges and its period.
     */
    static String receipt(Receipt receipt) {
        return Messages.format("personaldata.receipt", String.valueOf(receipt.getId()), receipt.getCourseFee(),
                date(receipt.getPeriodStart()), date(receipt.getPeriodEnd()));
    }

    /**
     * @param receipt a receipt.
     * @return who it was issued to, and when.
     */
    static String payer(Receipt receipt) {
        return Messages.format("personaldata.receipt.payer", receipt.getMemberName(), receipt.getMemberNif(),
                date(receipt.getIssueDate()));
    }

    /**
     * @param request a request of time off.
     * @return its kind and its days.
     */
    static String timeOff(LeaveRequest request) {
        return Messages.format("personaldata.timeOff", Messages.text("requests.type." + request.getType().name()),
                date(request.getStartDate()), date(request.getEndDate()));
    }

    /**
     * @param ticket a ticket.
     * @return its number, its facility and what is wrong.
     */
    static String ticket(HeldTicket ticket) {
        return Messages.format("personaldata.ticket", String.valueOf(ticket.id()), FacilityNames.of(ticket.facility()),
                Messages.text("ticket.type." + ticket.type().name()));
    }

    /**
     * @param periods a weekly schedule.
     * @return each day with its hours, in the order given.
     */
    static String schedule(List<WorkPeriod> periods) {
        return periods.stream().map(period -> Messages.format("personaldata.schedule.day",
                Messages.text("day." + period.getDay().name().toLowerCase(Locale.ROOT) + ".short"),
                TIME.format(period.getStart()), TIME.format(period.getEnd()))).collect(Collectors.joining(", "));
    }

    /**
     * @param purchase a purchase of passes.
     * @return when it was bought and how it was paid.
     */
    static String purchase(PassPurchase purchase) {
        return Messages.format("personaldata.purchase", moment(purchase.getPurchasedAt()), Messages.text(
                purchase.getPaymentMethod() == PassPaymentMethod.CARD ? "passes.card" : "passes.cash"));
    }

    /**
     * @param purchase a purchase of passes.
     * @return the discounts it had.
     */
    static String discounts(PassPurchase purchase) {
        return Messages.format("personaldata.purchase.discounts", purchase.getVolumePercent(),
                purchase.getMemberPercent(), purchase.getFamilyPercent());
    }

    /**
     * @param course a course waited for.
     * @return its name and since when.
     */
    static String waiting(WaitingCourse course) {
        return Messages.format("personaldata.waiting", course.course(), date(course.since()));
    }

    /**
     * @param comment a comment on a ticket.
     * @return the ticket and when it was written.
     */
    static String comment(HeldComment comment) {
        return Messages.format("personaldata.comment", String.valueOf(comment.ticketId()), moment(comment.at()));
    }

    /**
     * @param change a change to a ticket.
     * @return the ticket, what changed, from what to what and when.
     */
    static String change(HeldChange change) {
        String none = Messages.text("personaldata.change.none");
        return Messages.format("personaldata.change", String.valueOf(change.ticketId()),
                Messages.text("personaldata.change.field." + change.field(), change.field()),
                change.from().orElse(none), change.to().orElse(none), moment(change.at()));
    }

    /**
     * @param measurement a measurement of the pool water.
     * @return the pool and when.
     */
    static String measurement(HeldMeasurement measurement) {
        return Messages.format("personaldata.measurement", FacilityNames.of(measurement.pool()),
                moment(measurement.at()));
    }

    /**
     * @param course a course given.
     * @return its name and its dates.
     */
    static String coached(CoachedCourse course) {
        return Messages.format("personaldata.course", course.course(), date(course.startDate()),
                date(course.endDate()));
    }

    /**
     * @param request a right exercised.
     * @return the right and when.
     */
    static String request(PersonalDataRequest request) {
        return Messages.format("personaldata.request", Messages.text("personaldata.right." + request.getKind().name()),
                moment(request.getRequestedAt()));
    }

    /**
     * @param moment a day and an hour.
     * @return the day and the hour, as the window writes them.
     */
    static String moment(LocalDateTime moment) {
        return MOMENT.format(moment);
    }
}
