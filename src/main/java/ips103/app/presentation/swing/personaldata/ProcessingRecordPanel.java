package ips103.app.presentation.swing.personaldata;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.value.ProcessingActivity;
import ips103.app.domain.value.SecurityMeasure;
import ips103.app.presentation.swing.personaldata.Cards.Chip;
import ips103.app.presentation.swing.personaldata.Cards.Tone;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.presentation.utils.i18n.PersonNames;
import ips103.app.service.personaldata.PersonalDataRequestService.LoggedRequest;
import net.miginfocom.swing.MigLayout;

/**
 * The record of processing: what the club does with personal data and on what
 * basis, how it keeps them safe, and every right exercised, latest first.
 *
 * <p>
 * It only paints and tells what is pressed: {@link ProcessingRecordController}
 * talks to the use cases.
 */
public final class ProcessingRecordPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final String SEPARATOR = "  \u00b7  ";
    private static final Color MUTED = new Color(0x6B6B66);

    private final JLabel title = new JLabel();
    private final JLabel subtitle = new JLabel();
    private final Cards.Banner error = new Cards.Banner(Tone.ERROR);
    private final Cards.Column sections = new Cards.Column(
            new MigLayout("wrap 1, fillx, insets 0 0 0 8, gapy 12", "[grow,fill]", ""));
    private final JButton refresh = new JButton();
    private final JButton close = new JButton();
    private final transient PrivacyContact contact;
    private transient List<LoggedRequest> shown = List.of();
    private transient Runnable refreshAction = () -> {
    };
    private transient Runnable closeAction = () -> {
    };

    /**
     * Creates the record without the requests.
     *
     * @param contact who answers for the data.
     */
    public ProcessingRecordPanel(PrivacyContact contact) {
        super(new BorderLayout());
        assert contact != null : "the contact cannot be null";
        this.contact = contact;
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        subtitle.setForeground(MUTED);
        sections.setOpaque(false);
        JPanel content = new JPanel(new MigLayout("wrap 1, fill, insets 16 20 16 20, hidemode 2", "[grow,fill]",
                "[]2[]12[][grow,fill]12[]"));
        content.add(title);
        content.add(subtitle);
        content.add(error, "growx, wmin 0");
        JScrollPane scroll = new JScrollPane(sections);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        content.add(scroll, "grow, wmin 0, hmin 0");
        JPanel buttons = new JPanel(new MigLayout("insets 0", "push[][]", "[]"));
        buttons.add(refresh);
        buttons.add(close);
        content.add(buttons, "growx");
        add(content, BorderLayout.CENTER);
        refresh.addActionListener(event -> refreshAction.run());
        close.addActionListener(event -> closeAction.run());
        retranslate();
    }

    /** @param action reads the requests again. */
    public void setRefreshAction(Runnable action) {
        refreshAction = action;
    }

    /** @param action closes the window. */
    public void setCloseAction(Runnable action) {
        closeAction = action;
    }

    /**
     * Shows every request over personal data and clears any error.
     *
     * @param requests the requests, latest first.
     */
    public void showHistory(List<LoggedRequest> requests) {
        assert requests != null : "the requests cannot be null, but empty";
        shown = List.copyOf(requests);
        error.hideNotice();
        paint();
    }

    /**
     * Tells that the requests could not be read.
     *
     * @param message why, already translated.
     */
    public void showError(String message) {
        error.show(message);
        revalidate();
    }

    /** Applies the texts of the language in use. */
    public void retranslate() {
        title.setText(Messages.text("processing.title"));
        subtitle.setText(Messages.text("processing.subtitle"));
        refresh.setText(Messages.text("button.refresh"));
        close.setText(Messages.text("button.close"));
        paint();
    }

    /** @return the error shown, empty when there is none. */
    String errorText() {
        return error.plainText();
    }

    /** @return the cards of the blocks shown, in order. */
    List<Component> sectionCards() {
        return List.of(sections.getComponents());
    }

    private void paint() {
        sections.removeAll();
        sections.add(activities(), "growx, wmin 0");
        sections.add(Cards.section(Messages.text("processing.security"), Cards.column(Arrays
                .stream(SecurityMeasure.values()).map(ProcessingRecordPanel::card).toList(), "")), "growx, wmin 0");
        List<JPanel> cards = shown.stream().map(ProcessingRecordPanel::card).toList();
        sections.add(Cards.section(Messages.text("processing.history"),
                Cards.column(cards, Messages.text("processing.history.empty"))), "growx, wmin 0");
        sections.revalidate();
        sections.repaint();
    }

    /** What the club does with personal data, each activity with its grounds. */
    private JPanel activities() {
        JPanel body = new JPanel(new MigLayout("wrap 1, fillx, insets 0", "[grow,fill]", "[]8[]"));
        body.setOpaque(false);
        body.add(Cards.hint(Messages.format("processing.activities.hint", contact.controller(), contact.contact())),
                "growx, wmin 0");
        body.add(Cards.column(Arrays.stream(ProcessingActivity.values()).map(ProcessingRecordPanel::card).toList(),
                ""), "growx, wmin 0");
        return Cards.section(Messages.text("processing.activities"), body);
    }

    private static JPanel card(ProcessingActivity activity) {
        List<Chip> bases = activity.bases().stream()
                .map(basis -> new Chip(Tone.INFO, Messages.text("processing.basis." + basis.name()))).toList();
        String roles = activity.access().stream().map(role -> Messages.text("role." + role.name()))
                .collect(Collectors.joining(", "));
        return Cards.item(Messages.text("processing.activity." + activity.name()), bases, List.of(),
                Optional.of(Messages.format("processing.details", Messages.text("processing.data." + activity.name()),
                        Messages.text("processing.purpose." + activity.name()), roles,
                        Messages.text("processing.recipients." + activity.name()),
                        Messages.text("processing.retention." + activity.name()))));
    }

    private static JPanel card(SecurityMeasure measure) {
        return Cards.item(Messages.text("processing.measure." + measure.name()), List.of(), List.of(),
                Optional.of(Messages.text("processing.measure." + measure.name() + ".detail")));
    }

    private static JPanel card(LoggedRequest logged) {
        PersonalDataRequest request = logged.request();
        Person person = logged.person();
        String who = person.isErased() ? PersonNames.of("", "")
                : Messages.format("personaldata.requests.item", person.getName(), person.getSurname(), person.getNif());
        List<String> details = new ArrayList<>(List.of(
                Messages.format("personaldata.requests.asked", PersonalDataTexts.moment(request.getRequestedAt())),
                Messages.text(request.getActedBy() == request.getPersonId() ? "personaldata.requests.self"
                        : "personaldata.requests.onBehalf"),
                logged.username().orElse(Messages.text("personaldata.requests.noAccount"))));
        // A right exercised at once is resolved as it is asked: only a later decision is told.
        if (request.getResolvedAt() != null && !request.getResolvedAt().equals(request.getRequestedAt()))
            details.add(Messages.format("processing.history.resolved",
                    PersonalDataTexts.moment(request.getResolvedAt())));
        return Cards.item(who, List.of(
                new Chip(Tone.INFO, Messages.text("personaldata.right." + request.getKind().name())),
                RequestChips.status(request.getStatus())), List.of(), Optional.of(String.join(SEPARATOR, details)));
    }
}
