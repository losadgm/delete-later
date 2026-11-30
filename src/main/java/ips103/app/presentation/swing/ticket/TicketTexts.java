package ips103.app.presentation.swing.ticket;

import java.awt.Color;
import java.awt.Component;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.function.LongFunction;

import javax.swing.AbstractButton;
import javax.swing.JLabel;

import ips103.app.domain.entity.TicketHistoryEntry;
import ips103.app.domain.value.TicketCommentType;
import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.value.TicketType;
import ips103.app.presentation.utils.i18n.Messages;

/**
 * Texts, colors and formats shared by the ticket windows, so the list, the
 * detail and the dialogs show a ticket in the same way (consistency).
 */
public final class TicketTexts {
    /** Date and time as the windows show it. */
    public static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    /** Date as the windows show it. */
    public static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    /** Time as the windows show it. */
    public static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    /** Secondary text (hints, dates, counters). */
    public static final Color MUTED = new Color(0x5A5953);
    /** Text of an error. */
    public static final Color ERROR = new Color(0xB3261E);

    /** Background and text of the amber notices (somebody is waiting for you). */
    public static final Color WARNING_BACKGROUND = new Color(0xFFF4E0);
    public static final Color WARNING_TEXT = new Color(0x5C3A00);
    /** Background and text of the blue notices (information). */
    public static final Color INFO_BACKGROUND = new Color(0xEAF2FC);
    public static final Color INFO_TEXT = new Color(0x173F75);
    /** Background and text of the red notices (errors). */
    public static final Color ERROR_BACKGROUND = new Color(0xFDECEA);
    public static final Color ERROR_TEXT = new Color(0x8C1D18);

    /** Key of the history field that records the status. */
    private static final String STATUS_FIELD = "status";
    /** Key of the history field that records the assignee. */
    private static final String ASSIGNEE_FIELD = "assignee";

    private TicketTexts() {
    }

    /**
     * @param id id of the ticket.
     * @return the reference of the ticket as the user reads it.
     */
    public static String reference(long id) {
        return "#" + id;
    }

    /**
     * @param text text written by a person (a name, a comment).
     * @return the text ready to go inside the HTML of a label.
     */
    public static String html(String text) {
        return text == null ? "" : text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /**
     * @param status status of a ticket.
     * @return its name in the language in use (never the name of the enum).
     */
    public static String status(TicketStatus status) {
        return status == null ? "" : Messages.text("ticket.status." + status.name());
    }

    /**
     * @param type type of a ticket.
     * @return its name in the language in use.
     */
    public static String type(TicketType type) {
        return type == null ? "" : Messages.text("ticket.type." + type.name());
    }

    /**
     * @param kind kind of a comment.
     * @return its label in the language in use.
     */
    public static String kind(TicketCommentType kind) {
        return kind == null ? "" : Messages.text("ticket.comment.kind." + kind.name());
    }

    /**
     * @param dateTime date and time to show.
     * @return it formatted, empty if there is none.
     */
    public static String dateTime(LocalDateTime dateTime) {
        return dateTime == null ? "" : DATE_TIME.format(dateTime);
    }

    /**
     * @param date date to show.
     * @return it formatted, empty if there is none.
     */
    public static String date(LocalDate date) {
        return date == null ? "" : DATE.format(date);
    }

    /**
     * Color of the text of a status. The status is always written, so the color
     * only helps: it never carries the meaning alone.
     *
     * @param status status of a ticket.
     * @return the color of its text.
     */
    public static Color statusColor(TicketStatus status) {
        if (status == null)
            return MUTED;
        return switch (status) {
            case OPEN -> new Color(0x3F3E3A);
            case ASSIGNED -> new Color(0x173F75);
            case PENDING_RESPONSE -> new Color(0x7A4300);
            case CLOSED -> new Color(0x1F4A33);
        };
    }

    /**
     * Background of the label of a status in the detail of a ticket.
     *
     * @param status status of a ticket.
     * @return the color of its background.
     */
    public static Color statusBackground(TicketStatus status) {
        if (status == null)
            return new Color(0xECECE8);
        return switch (status) {
            case OPEN -> new Color(0xECECE8);
            case ASSIGNED -> new Color(0xE3EDFA);
            case PENDING_RESPONSE -> new Color(0xFFF0D6);
            case CLOSED -> new Color(0xDDEBE2);
        };
    }

    /**
     * @param name full name of a person.
     * @return its initials (up to two letters), for the avatar of a comment.
     */
    public static String initials(String name) {
        if (name == null || name.isBlank())
            return "?";
        StringBuilder initials = new StringBuilder();
        for (String part : name.strip().split("\\s+")) {
            if (!part.isEmpty() && Character.isLetter(part.charAt(0)))
                initials.append(Character.toUpperCase(part.charAt(0)));
            if (initials.length() == 2)
                break;
        }
        return initials.length() == 0 ? "?" : initials.toString();
    }

    /**
     * Writes an entry of the history of a ticket as one line that explains it:
     * when it happened, who did it and what changed.
     *
     * @param entry entry of the history.
     * @param names name of an employee by id.
     * @return the line, with its date and time first.
     */
    public static String historyLine(TicketHistoryEntry entry, LongFunction<String> names) {
        assert entry != null : "the entry cannot be null";
        assert names != null : "the names cannot be null";

        return dateTime(entry.getChangedAt()) + "  ·  " + historySentence(entry, names);
    }

    /**
     * @param entry entry of the history.
     * @param names name of an employee by id.
     * @return what the entry means, without its date.
     */
    public static String historySentence(TicketHistoryEntry entry, LongFunction<String> names) {
        String who = entry.getChangedById() == null ? Messages.text("ticket.history.system")
                : names.apply(entry.getChangedById());
        if (STATUS_FIELD.equals(entry.getField()))
            return statusSentence(who, entry.getOldValue(), entry.getNewValue());
        if (ASSIGNEE_FIELD.equals(entry.getField()))
            return assigneeSentence(who, entry.getOldValue(), entry.getNewValue(), names);
        return Messages.format("ticket.history.other", who, entry.getField(), valueOrDash(entry.getOldValue()),
                valueOrDash(entry.getNewValue()));
    }

    private static String statusSentence(String who, String oldValue, String newValue) {
        String newStatus = statusName(newValue);
        if (oldValue == null)
            return Messages.format("ticket.history.created", who, newStatus);
        String oldStatus = statusName(oldValue);
        if (TicketStatus.CLOSED.name().equals(newValue))
            return Messages.format("ticket.history.closed", who, oldStatus, newStatus);
        if (TicketStatus.PENDING_RESPONSE.name().equals(newValue))
            return Messages.format("ticket.history.detailsRequested", who, oldStatus, newStatus);
        if (TicketStatus.PENDING_RESPONSE.name().equals(oldValue))
            return Messages.format("ticket.history.replied", who, oldStatus, newStatus);
        return Messages.format("ticket.history.status", who, oldStatus, newStatus);
    }

    private static String assigneeSentence(String who, String oldValue, String newValue, LongFunction<String> names) {
        if (newValue == null)
            return Messages.format("ticket.history.unassigned", who, employeeName(oldValue, names));
        if (oldValue == null)
            return Messages.format("ticket.history.assigned", who, employeeName(newValue, names));
        return Messages.format("ticket.history.reassigned", who, employeeName(oldValue, names),
                employeeName(newValue, names));
    }

    /** The history keeps the status by the name of the enum: it is shown translated. */
    private static String statusName(String value) {
        if (value == null)
            return "-";
        try {
            return status(TicketStatus.valueOf(value));
        } catch (IllegalArgumentException unknown) {
            return value;
        }
    }

    /** The history keeps the assignee by its id: it is shown by its name. */
    private static String employeeName(String value, LongFunction<String> names) {
        if (value == null)
            return "-";
        try {
            return names.apply(Long.parseLong(value));
        } catch (NumberFormatException notAnId) {
            return value;
        }
    }

    private static String valueOrDash(String value) {
        return value == null ? "-" : value;
    }

    /**
     * Sets the text of a button. A {@code &} in the text marks the letter of its
     * mnemonic (Alt + letter), which is underlined and not written.
     *
     * @param button button to label.
     * @param text   text with its mnemonic marked, or without one.
     */
    public static void label(AbstractButton button, String text) {
        int mark = text.indexOf('&');
        if (mark < 0 || mark == text.length() - 1) {
            button.setText(text);
            button.setMnemonic(0);
            return;
        }
        String clean = text.substring(0, mark) + text.substring(mark + 1);
        button.setText(clean);
        button.setMnemonic(Character.toUpperCase(clean.charAt(mark)));
        button.setDisplayedMnemonicIndex(mark);
    }

    /**
     * Sets the text of the label of a field. A {@code &} in the text marks the
     * letter that, with Alt, moves the focus to the field.
     *
     * @param label  label of the field.
     * @param text   text with its mnemonic marked, or without one.
     * @param target field the label belongs to.
     */
    public static void label(JLabel label, String text, Component target) {
        label.setLabelFor(target);
        int mark = text.indexOf('&');
        if (mark < 0 || mark == text.length() - 1) {
            label.setText(text);
            label.setDisplayedMnemonic(0);
            return;
        }
        String clean = text.substring(0, mark) + text.substring(mark + 1);
        label.setText(clean);
        label.setDisplayedMnemonic(Character.toUpperCase(clean.charAt(mark)));
        label.setDisplayedMnemonicIndex(mark);
    }
}