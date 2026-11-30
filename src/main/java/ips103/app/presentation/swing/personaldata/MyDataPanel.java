package ips103.app.presentation.swing.personaldata;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.entity.Pass;
import ips103.app.domain.entity.PassPurchase;
import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.entity.Receipt;
import ips103.app.domain.value.BookingStatus;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.domain.value.MemberCourse;
import ips103.app.domain.value.TicketStatus;
import ips103.app.presentation.swing.personaldata.Cards.Chip;
import ips103.app.presentation.swing.personaldata.Cards.Tone;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.personaldata.PersonalDataService.HeldBooking;
import ips103.app.service.personaldata.PersonalDataService.HeldComment;
import ips103.app.service.personaldata.PersonalDataService.HeldTicket;
import ips103.app.service.personaldata.PersonalDataService.PersonalData;
import net.miginfocom.swing.MigLayout;

/**
 * What the club keeps about the person signed in, block by block, with what they
 * can do about it: erase, correct and download their data.
 *
 * <p>
 * It only paints and tells what is pressed: {@link MyDataController} talks to the
 * use cases.
 */
public final class MyDataPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final Color MUTED = new Color(0x6B6B66);

    private final JLabel title = new JLabel();
    private final JLabel subtitle = new JLabel();
    private final Cards.Banner error = new Cards.Banner(Tone.ERROR);
    private final Cards.Banner pendingErasure = new Cards.Banner(Tone.WARNING);
    private final Cards.Banner pendingNifChange = new Cards.Banner(Tone.INFO);
    private final Cards.Column sections = new Cards.Column(
            new MigLayout("wrap 1, fillx, insets 0 0 0 8, gapy 12", "[grow,fill]", ""));
    private final JButton refresh = new JButton();
    private final JButton close = new JButton();
    private final JButton erase = new JButton();
    private final JButton correct = new JButton();
    private final JButton download = new JButton();
    private final JCheckBox findable = new JCheckBox();
    private final PrivacyNotice notice = new PrivacyNotice(PrivacyNotice.Audience.PERSON);
    private transient Optional<PersonalData> shown = Optional.empty();
    private transient Runnable refreshAction = () -> {
    };
    private transient Runnable closeAction = () -> {
    };
    private transient Runnable eraseAction = () -> {
    };
    private transient Runnable correctAction = () -> {
    };
    private transient Runnable downloadAction = () -> {
    };
    private transient Consumer<Boolean> findableAction = chosen -> {
    };

    /** Creates the panel without data. */
    public MyDataPanel() {
        super(new BorderLayout());
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        subtitle.setForeground(MUTED);
        sections.setOpaque(false);
        findable.setOpaque(false);
        JPanel content = new JPanel(new MigLayout("wrap 1, fill, insets 16 20 16 20, hidemode 2", "[grow,fill]",
                "[]2[]12[][][][grow,fill]12[]"));
        content.add(title);
        content.add(subtitle);
        content.add(error, "growx, wmin 0");
        content.add(pendingErasure, "growx, wmin 0");
        content.add(pendingNifChange, "growx, wmin 0");
        JScrollPane scroll = new JScrollPane(sections);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        content.add(scroll, "grow, wmin 0, hmin 0");
        JPanel buttons = new JPanel(new MigLayout("insets 0", "[][][]push[][]", "[]"));
        buttons.add(erase);
        buttons.add(correct);
        buttons.add(download);
        buttons.add(refresh);
        buttons.add(close);
        content.add(buttons, "growx");
        add(content, BorderLayout.CENTER);
        correct.addActionListener(event -> correctAction.run());
        correct.setEnabled(false);
        download.addActionListener(event -> downloadAction.run());
        download.setEnabled(false);
        // Only a click decides: painting the data again sets the box without asking anything.
        findable.addActionListener(event -> findableAction.accept(findable.isSelected()));
        refresh.addActionListener(event -> refreshAction.run());
        close.addActionListener(event -> closeAction.run());
        erase.addActionListener(event -> eraseAction.run());
        erase.setEnabled(false);
        retranslate();
    }

    /** @param action reads the data again. */
    public void setRefreshAction(Runnable action) {
        refreshAction = action;
    }

    /** @param action asks the person to confirm that they want their data erased. */
    public void setEraseAction(Runnable action) {
        eraseAction = action;
    }

    /** @param action lets the person correct their data. */
    public void setCorrectAction(Runnable action) {
        correctAction = action;
    }

    /** @param action receives whether the person lets other members find them. */
    public void setFindableAction(Consumer<Boolean> action) {
        findableAction = action;
    }

    /** @param action saves the data of the person in a file. */
    public void setDownloadAction(Runnable action) {
        downloadAction = action;
    }

    /** @param action closes the window. */
    public void setCloseAction(Runnable action) {
        closeAction = action;
    }

    /**
     * Shows the data of the person and clears any error.
     *
     * @param data the data of the person.
     */
    public void showData(PersonalData data) {
        assert data != null : "the data cannot be null";
        shown = Optional.of(data);
        error.hideNotice();
        paint(data);
    }

    /**
     * Tells that the data could not be read, keeping what was shown.
     *
     * @param message why, already translated.
     */
    public void showError(String message) {
        error.show(message);
        revalidate();
    }

    /** Applies the texts of the language in use. */
    public void retranslate() {
        title.setText(Messages.text("personaldata.title"));
        subtitle.setText(Messages.text("personaldata.subtitle"));
        refresh.setText(Messages.text("button.refresh"));
        close.setText(Messages.text("button.close"));
        erase.setText(Messages.text("personaldata.erase"));
        correct.setText(Messages.text("personaldata.correct"));
        correct.setToolTipText(Messages.text("personaldata.correct.hint"));
        download.setText(Messages.text("personaldata.download"));
        download.setToolTipText(Messages.text("personaldata.download.hint"));
        shown.ifPresent(this::paint);
    }

    /** @return the box that lets other members find the person. */
    JCheckBox findableBox() {
        return findable;
    }

    /** @return the button that downloads the data, enabled once they are read. */
    JButton downloadButton() {
        return download;
    }

    /** @return the button that opens the correction, enabled once the data are read. */
    JButton correctButton() {
        return correct;
    }

    /** @return the button that asks for the erasure, enabled until it is asked for. */
    JButton eraseButton() {
        return erase;
    }

    /** @return the error shown, empty when there is none. */
    String errorText() {
        return error.plainText();
    }

    /** @return the notice of the NIF asked for, empty when there is none. */
    String pendingNifChangeText() {
        return pendingNifChange.plainText();
    }

    /** @return the notice of the erasure asked for, empty when there is none. */
    String pendingErasureText() {
        return pendingErasure.plainText();
    }

    /** @return the cards of the blocks shown, in order. */
    List<Component> sectionCards() {
        return List.of(sections.getComponents());
    }

    private void paint(PersonalData data) {
        // An erasure cannot be withdrawn: once asked for, the notice says so until it is done.
        Optional<PersonalDataRequest> asked = data.pendingErasure();
        erase.setEnabled(asked.isEmpty());
        erase.setToolTipText(Messages.text(asked.isEmpty() ? "personaldata.erase.hint"
                : "validation.personaldata.erase.alreadyRequested"));
        asked.ifPresentOrElse(request -> pendingErasure.show(Messages.format("personaldata.erase.pending",
                PersonalDataTexts.moment(request.getRequestedAt()))), pendingErasure::hideNotice);
        correct.setEnabled(true);
        download.setEnabled(true);
        data.pendingNifChange().ifPresentOrElse(request -> pendingNifChange.show(Messages.format(
                "personaldata.correct.nifPending", PersonalDataTexts.moment(request.getRequestedAt()),
                request.getDetail())), pendingNifChange::hideNotice);
        sections.removeAll();
        add(section("personaldata.section.profile", ProfileGrid.of(data)));
        findable.setSelected(data.findable());
        add(section("personaldata.section.privacy", privacy()));
        // A block shows when the person holds the role it hangs from, or once held it.
        data.membership().ifPresent(membership -> {
            add(list("personaldata.section.passes", data.passes().stream().map(MyDataPanel::card).toList()));
            add(list("personaldata.section.purchases",
                    membership.purchases().stream().map(MyDataPanel::card).toList()));
            add(list("personaldata.section.bookings", data.bookings().stream().map(MyDataPanel::card).toList()));
            add(list("personaldata.section.courses", data.courses().stream().map(MyDataPanel::card).toList()));
            add(list("personaldata.section.waiting", membership.waiting().stream()
                    .map(course -> Cards.item(PersonalDataTexts.waiting(course), List.of())).toList()));
            add(list("personaldata.section.receipts", data.receipts().stream().map(MyDataPanel::card).toList()));
        });
        data.employment().ifPresent(employment -> {
            add(list("personaldata.section.timeOff", data.timeOff().stream().map(MyDataPanel::card).toList()));
            add(list("personaldata.section.tickets", data.tickets().stream().map(MyDataPanel::card).toList()));
            add(list("personaldata.section.comments", employment.comments().stream().map(MyDataPanel::card).toList()));
            add(list("personaldata.section.changes", employment.changes().stream()
                    .map(change -> Cards.item(PersonalDataTexts.change(change), List.of())).toList()));
            add(list("personaldata.section.measurements", employment.measurements().stream()
                    .map(measurement -> Cards.item(PersonalDataTexts.measurement(measurement), List.of())).toList()));
            add(list("personaldata.section.coached", employment.coached().stream()
                    .map(course -> Cards.item(PersonalDataTexts.coached(course), List.of())).toList()));
        });
        add(list("personaldata.section.requests",
                data.requests().stream().map(request -> card(request, data.person().getId())).toList()));
        sections.revalidate();
        sections.repaint();
    }

    /** Who processes the data and why, and whether other members may find the person. */
    private JPanel privacy() {
        findable.setText(Messages.text("personaldata.findable"));
        notice.retranslate();
        JPanel panel = new JPanel(new MigLayout("wrap 1, fillx, insets 0", "[grow,fill]", "[]8[]2[]"));
        panel.setOpaque(false);
        panel.add(notice, "growx, wmin 0");
        panel.add(findable, "growx");
        panel.add(Cards.hint(Messages.text("personaldata.findable.hint")), "growx, wmin 0");
        return panel;
    }

    private void add(JPanel section) {
        sections.add(section, "growx, wmin 0");
    }

    private static JPanel section(String titleKey, Component body) {
        return Cards.section(Messages.text(titleKey), body);
    }

    /** A block of items, each in its card, or a line that says there is none. */
    private static JPanel list(String titleKey, List<JPanel> items) {
        return section(titleKey, Cards.column(items, Messages.text("personaldata.empty")));
    }

    private static JPanel card(Pass pass) {
        // What a pass cost is known only when it was bought through a purchase.
        List<Chip> chips = Optional.ofNullable(pass.getPaidCents())
                .map(cents -> List.of(new Chip(Tone.NEUTRAL, PersonalDataTexts.money(cents)))).orElse(List.of());
        return Cards.item(PersonalDataTexts.pass(pass), chips);
    }

    private static JPanel card(HeldBooking booking) {
        Chip kind = new Chip(Tone.NEUTRAL, Messages.text("booking.kind." + booking.kind().name()));
        Chip status = new Chip(booking.status() == BookingStatus.ACTIVE ? Tone.SUCCESS : Tone.NEUTRAL,
                Messages.text("booking.status." + booking.status().name()));
        Chip people = new Chip(Tone.NEUTRAL, Messages.format("personaldata.booking.attendees", booking.attendees()));
        List<Chip> chips = booking.booker()
                ? List.of(kind, status, people, new Chip(Tone.HIGHLIGHT, Messages.text("personaldata.booking.booker")))
                : List.of(kind, status, people);
        return Cards.item(PersonalDataTexts.booking(booking), chips);
    }

    private static JPanel card(MemberCourse course) {
        List<Chip> chips = new ArrayList<>(List.of(new Chip(Tone.NEUTRAL,
                Messages.format("personaldata.course.enrolled", PersonalDataTexts.date(course.enrolledOn())))));
        course.cancelledOn().ifPresent(left -> chips.add(new Chip(Tone.NEUTRAL,
                Messages.format("personaldata.course.left", PersonalDataTexts.date(left)))));
        chips.add(new Chip(Tone.NEUTRAL, PersonalDataTexts.money(course.monthlyFeeCents())));
        return Cards.item(PersonalDataTexts.course(course), chips);
    }

    private static JPanel card(Receipt receipt) {
        return Cards.item(PersonalDataTexts.receipt(receipt),
                List.of(new Chip(Tone.NEUTRAL, PersonalDataTexts.money(receipt.getAmountCents()))), List.of(),
                Optional.of(PersonalDataTexts.payer(receipt)));
    }

    private static JPanel card(LeaveRequest request) {
        return Cards.item(PersonalDataTexts.timeOff(request), List.of(new Chip(toneOf(request.getStatus()),
                Messages.text("requests.status." + request.getStatus().name()))));
    }

    private static JPanel card(HeldTicket ticket) {
        Chip status = new Chip(ticket.status() == TicketStatus.CLOSED ? Tone.NEUTRAL : Tone.INFO,
                Messages.text("ticket.status." + ticket.status().name()));
        List<JComponent> chips = new ArrayList<>(List.of(status));
        ticket.involvement().forEach(involvement -> chips.add(new Chip(Tone.HIGHLIGHT,
                Messages.text("personaldata.ticket.involvement." + involvement.name()))));
        return Cards.item(PersonalDataTexts.ticket(ticket), chips, List.of(), Optional.of(ticket.description()));
    }

    private static JPanel card(PassPurchase purchase) {
        return Cards.item(PersonalDataTexts.purchase(purchase),
                List.of(new Chip(Tone.NEUTRAL, PersonalDataTexts.money(purchase.getTotalCents()))), List.of(),
                Optional.of(PersonalDataTexts.discounts(purchase)));
    }

    private static JPanel card(HeldComment comment) {
        return Cards.item(PersonalDataTexts.comment(comment), List.of(new Chip(Tone.NEUTRAL,
                Messages.text("ticket.comment.kind." + comment.kind().name()))), List.of(),
                Optional.of(comment.text()));
    }

    private static JPanel card(PersonalDataRequest request, long personId) {
        boolean self = request.getActedBy() == personId;
        return Cards.item(PersonalDataTexts.request(request), List.of(
                RequestChips.status(request.getStatus()),
                new Chip(self ? Tone.HIGHLIGHT : Tone.INFO,
                        Messages.text(self ? "personaldata.request.self" : "personaldata.request.onBehalf"))));
    }

    /** Granted holds, denied cannot be, pending is under way. */
    private static Tone toneOf(LeaveRequestStatus status) {
        return switch (status) {
            case APPROVED -> Tone.SUCCESS;
            case DENIED -> Tone.ERROR;
            case PENDING -> Tone.INFO;
        };
    }
}
