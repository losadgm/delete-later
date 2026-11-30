package ips103.app.service.personaldata.impl.export;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.entity.Pass;
import ips103.app.domain.entity.PassPurchase;
import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.entity.Receipt;
import ips103.app.domain.entity.WorkPeriod;
import ips103.app.domain.value.MemberCourse;
import ips103.app.service.exceptions.UnexpectedException;
import ips103.app.service.personaldata.PersonalDataService.CoachedCourse;
import ips103.app.service.personaldata.PersonalDataService.Employment;
import ips103.app.service.personaldata.PersonalDataService.HeldBooking;
import ips103.app.service.personaldata.PersonalDataService.HeldChange;
import ips103.app.service.personaldata.PersonalDataService.HeldComment;
import ips103.app.service.personaldata.PersonalDataService.HeldMeasurement;
import ips103.app.service.personaldata.PersonalDataService.HeldTicket;
import ips103.app.service.personaldata.PersonalDataService.Membership;
import ips103.app.service.personaldata.PersonalDataService.PersonalData;
import ips103.app.service.personaldata.PersonalDataService.WaitingCourse;

/**
 * The data of a person as a ZIP with one CSV per block, so they can take them to
 * another service: the profile, then what hangs from each role, then the requests.
 */
public final class DataPackage {
    private static final String ACTIVE = "ACTIVE";
    private static final String ENDED = "ENDED";

    private DataPackage() {
    }

    /**
     * Writes the data of a person.
     *
     * @param data the data of the person.
     * @return the ZIP, one CSV per block, even an empty one.
     */
    public static byte[] of(PersonalData data) {
        assert data != null : "the data cannot be null";
        Map<String, CsvTable> tables = new LinkedHashMap<>();
        tables.put("profile.csv", profile(data));
        tables.put("passes.csv", passes(data));
        tables.put("pass-purchases.csv", purchases(data));
        tables.put("bookings.csv", bookings(data));
        tables.put("courses.csv", courses(data));
        tables.put("waiting-lists.csv", waiting(data));
        tables.put("receipts.csv", receipts(data));
        tables.put("schedule.csv", schedule(data));
        tables.put("time-off.csv", timeOff(data));
        tables.put("tickets.csv", tickets(data));
        tables.put("ticket-comments.csv", comments(data));
        tables.put("ticket-changes.csv", changes(data));
        tables.put("pool-measurements.csv", measurements(data));
        tables.put("courses-given.csv", coached(data));
        tables.put("requests.csv", requests(data));
        return zip(tables);
    }

    private static CsvTable profile(PersonalData data) {
        Person person = data.person();
        Optional<Membership> membership = data.membership();
        Optional<Employment> employment = data.employment();
        return new CsvTable("nif", "name", "surname", "email", "addressLine1", "addressLine2", "username", "role",
                "findable", "memberNumber", "membership", "category", "familyEligible", "employeeNumber",
                "employment", "workTeam")
                .row(person.getNif(), person.getName(), person.getSurname(), person.getEmail(),
                        person.getAddressLine1(), person.getAddressLine2(),
                        data.account().map(account -> account.username()),
                        data.account().map(account -> account.role()), data.findable(),
                        membership.map(Membership::number),
                        membership.map(found -> found.active() ? ACTIVE : ENDED),
                        membership.map(Membership::category), membership.map(Membership::familyEligible),
                        employment.map(Employment::number),
                        employment.map(found -> found.active() ? ACTIVE : ENDED),
                        employment.flatMap(Employment::workTeam));
    }

    private static CsvTable purchases(PersonalData data) {
        CsvTable table = new CsvTable("purchasedAt", "subtotalCents", "volumePercent", "memberPercent",
                "familyPercent", "totalCents", "paymentMethod");
        for (PassPurchase purchase : data.membership().map(Membership::purchases).orElse(List.of()))
            table.row(purchase.getPurchasedAt(), purchase.getSubtotalCents(), purchase.getVolumePercent(),
                    purchase.getMemberPercent(), purchase.getFamilyPercent(), purchase.getTotalCents(),
                    purchase.getPaymentMethod());
        return table;
    }

    private static CsvTable waiting(PersonalData data) {
        CsvTable table = new CsvTable("course", "since");
        for (WaitingCourse course : data.membership().map(Membership::waiting).orElse(List.of()))
            table.row(course.course(), course.since());
        return table;
    }

    private static CsvTable schedule(PersonalData data) {
        CsvTable table = new CsvTable("day", "start", "end");
        for (WorkPeriod period : data.employment().map(Employment::schedule).orElse(List.of()))
            table.row(period.getDay(), period.getStart(), period.getEnd());
        return table;
    }

    private static CsvTable comments(PersonalData data) {
        CsvTable table = new CsvTable("ticket", "kind", "writtenAt", "text");
        for (HeldComment comment : data.employment().map(Employment::comments).orElse(List.of()))
            table.row(comment.ticketId(), comment.kind(), comment.at(), comment.text());
        return table;
    }

    private static CsvTable changes(PersonalData data) {
        CsvTable table = new CsvTable("ticket", "field", "from", "to", "changedAt");
        for (HeldChange change : data.employment().map(Employment::changes).orElse(List.of()))
            table.row(change.ticketId(), change.field(), change.from(), change.to(), change.at());
        return table;
    }

    private static CsvTable measurements(PersonalData data) {
        CsvTable table = new CsvTable("pool", "measuredAt");
        for (HeldMeasurement measurement : data.employment().map(Employment::measurements).orElse(List.of()))
            table.row(measurement.pool(), measurement.at());
        return table;
    }

    private static CsvTable coached(PersonalData data) {
        CsvTable table = new CsvTable("course", "startDate", "endDate");
        for (CoachedCourse course : data.employment().map(Employment::coached).orElse(List.of()))
            table.row(course.course(), course.startDate(), course.endDate());
        return table;
    }

    private static CsvTable passes(PersonalData data) {
        CsvTable table = new CsvTable("purchasedOn", "usesBought", "usesLeft", "paidCents");
        for (Pass pass : data.passes())
            table.row(pass.getPurchasedOn(), pass.getUsesBought(), pass.getUsesLeft(), pass.getPaidCents());
        return table;
    }

    private static CsvTable bookings(PersonalData data) {
        CsvTable table = new CsvTable("facility", "kind", "start", "end", "status", "booker", "attendees");
        for (HeldBooking booking : data.bookings())
            table.row(booking.facility(), booking.kind(), booking.start(), booking.end(), booking.status(),
                    booking.booker(), booking.attendees());
        return table;
    }

    private static CsvTable courses(PersonalData data) {
        CsvTable table = new CsvTable("course", "enrolledOn", "leftOn", "startDate", "endDate", "monthlyFeeCents");
        for (MemberCourse course : data.courses())
            table.row(course.course(), course.enrolledOn(), course.cancelledOn(), course.startDate(),
                    course.endDate(), course.monthlyFeeCents());
        return table;
    }

    private static CsvTable receipts(PersonalData data) {
        CsvTable table = new CsvTable("issueDate", "payerName", "payerNif", "description", "periodStart",
                "periodEnd", "amountCents");
        for (Receipt receipt : data.receipts())
            table.row(receipt.getIssueDate(), receipt.getMemberName(), receipt.getMemberNif(),
                    receipt.getDescription(), receipt.getPeriodStart(), receipt.getPeriodEnd(),
                    receipt.getAmountCents());
        return table;
    }

    private static CsvTable timeOff(PersonalData data) {
        CsvTable table = new CsvTable("type", "startDate", "endDate", "status");
        for (LeaveRequest request : data.timeOff())
            table.row(request.getType(), request.getStartDate(), request.getEndDate(), request.getStatus());
        return table;
    }

    private static CsvTable tickets(PersonalData data) {
        CsvTable table = new CsvTable("ticket", "facility", "type", "status", "openedOn", "involvement",
                "description");
        for (HeldTicket ticket : data.tickets())
            table.row(ticket.id(), ticket.facility(), ticket.type(), ticket.status(), ticket.openedOn(),
                    ticket.involvement().stream().map(Enum::name).collect(Collectors.joining(" ")),
                    ticket.description());
        return table;
    }

    private static CsvTable requests(PersonalData data) {
        long personId = data.person().getId();
        CsvTable table = new CsvTable("right", "requestedAt", "byThePerson", "status", "resolvedAt");
        for (PersonalDataRequest request : data.requests())
            table.row(request.getKind(), request.getRequestedAt(), request.getActedBy() == personId,
                    request.getStatus(), request.getResolvedAt());
        return table;
    }

    private static byte[] zip(Map<String, CsvTable> tables) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes, StandardCharsets.UTF_8)) {
            for (Map.Entry<String, CsvTable> table : tables.entrySet()) {
                zip.putNextEntry(new ZipEntry(table.getKey()));
                zip.write(table.getValue().text().getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        } catch (IOException failure) {
            throw new UnexpectedException("The data could not be packed", failure);
        }
        return bytes.toByteArray();
    }
}
