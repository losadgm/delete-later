package ips103.app.presentation.swing.personaldata;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;

import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.value.PersonalDataRight;
import ips103.app.presentation.swing.personaldata.Cards.Chip;
import ips103.app.presentation.swing.personaldata.Cards.Tone;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.personaldata.PersonalDataRequestService.PendingRequest;
import net.miginfocom.swing.MigLayout;

/**
 * The requests over personal data the administrator has to answer, with the day
 * each has to be answered by, and a way to act for someone without an account.
 *
 * <p>
 * It only paints and tells what is pressed: {@link PersonalDataRequestsController}
 * talks to the use cases.
 */
public final class PersonalDataRequestsPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    /** Days before the deadline from which a request is marked as close to it. */
    static final int CLOSE_TO_DEADLINE_DAYS = 7;
    private static final Color MUTED = new Color(0x6B6B66);
    private static final Color ERROR = new Color(0xB3261E);

    private final JLabel title = new JLabel();
    private final JLabel subtitle = new JLabel();
    private final Cards.Banner error = new Cards.Banner(Tone.ERROR);
    private final Cards.Column sections = new Cards.Column(
            new MigLayout("wrap 1, fillx, insets 0 0 0 8, gapy 12", "[grow,fill]", ""));
    private final JTextField nif = new JTextField();
    private final JLabel nifLabel = new JLabel();
    private final JLabel nifError = new JLabel();
    private final JButton register = new JButton();
    private final JButton download = new JButton();
    private final JButton refresh = new JButton();
    private final JButton close = new JButton();
    private final List<JButton> carryOutButtons = new ArrayList<>();
    private transient List<PendingRequest> shown = List.of();
    private LocalDate today = LocalDate.EPOCH;
    private transient Runnable refreshAction = () -> {
    };
    private transient Runnable closeAction = () -> {
    };
    private transient Consumer<String> registerAction = typed -> {
    };
    private transient Consumer<String> downloadAction = typed -> {
    };
    private transient Consumer<PendingRequest> carryOutAction = request -> {
    };
    private transient Consumer<PendingRequest> rejectAction = request -> {
    };

    /** Creates the panel without requests. */
    public PersonalDataRequestsPanel() {
        super(new BorderLayout());
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        subtitle.setForeground(MUTED);
        nifLabel.setLabelFor(nif);
        nifError.setForeground(ERROR);
        nifError.setVisible(false);
        register.setFont(register.getFont().deriveFont(Font.BOLD));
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
        register.addActionListener(event -> registerAction.accept(nif.getText()));
        download.addActionListener(event -> downloadAction.accept(nif.getText()));
        nif.addActionListener(event -> registerAction.accept(nif.getText()));
        retranslate();
    }

    /** @param action reads the pending requests again. */
    public void setRefreshAction(Runnable action) {
        refreshAction = action;
    }

    /** @param action closes the window. */
    public void setCloseAction(Runnable action) {
        closeAction = action;
    }

    /** @param action registers the erasure of the NIF typed. */
    public void setRegisterAction(Consumer<String> action) {
        registerAction = action;
    }

    /** @param action saves the data of the NIF typed in a file. */
    public void setDownloadAction(Consumer<String> action) {
        downloadAction = action;
    }

    /** @param action carries out an erasure or applies a change of NIF. */
    public void setCarryOutAction(Consumer<PendingRequest> action) {
        carryOutAction = action;
    }

    /** @param action turns down a change of NIF. */
    public void setRejectAction(Consumer<PendingRequest> action) {
        rejectAction = action;
    }

    /**
     * Shows the pending requests and clears any error.
     *
     * @param requests the requests, oldest first.
     * @param today    the day of today, to tell how close each deadline is.
     */
    public void showRequests(List<PendingRequest> requests, LocalDate today) {
        assert requests != null : "the requests cannot be null, but empty";
        assert today != null : "the day cannot be null";
        shown = List.copyOf(requests);
        this.today = today;
        error.hideNotice();
        paint();
    }

    /**
     * Tells that the requests could not be read or handled.
     *
     * @param message why, already translated.
     */
    public void showError(String message) {
        error.show(message);
        revalidate();
    }

    /**
     * Tells under the NIF why it could not be registered or downloaded.
     *
     * @param message why, already translated.
     */
    public void showRegisterError(String message) {
        nifError.setText(message);
        nifError.setVisible(true);
        revalidate();
    }

    /** Empties the NIF and its error, ready for the next one. */
    public void clearRegister() {
        nif.setText("");
        nifError.setVisible(false);
    }

    /** Applies the texts of the language in use. */
    public void retranslate() {
        title.setText(Messages.text("personaldata.requests.title"));
        subtitle.setText(Messages.text("personaldata.requests.subtitle"));
        refresh.setText(Messages.text("button.refresh"));
        close.setText(Messages.text("button.close"));
        nifLabel.setText(Messages.text("personaldata.requests.register.nif"));
        register.setText(Messages.text("personaldata.requests.register"));
        download.setText(Messages.text("personaldata.requests.download"));
        paint();
    }

    /** @return the error shown, empty when there is none. */
    String errorText() {
        return error.plainText();
    }

    /** @return the field of the NIF of someone without an account. */
    JTextField nifField() {
        return nif;
    }

    /** @return whether the NIF shows why it could not be used. */
    boolean hasRegisterError() {
        return nifError.isVisible();
    }

    /** @return the buttons that carry out each request, in the order of the list. */
    List<JButton> carryOutButtons() {
        return List.copyOf(carryOutButtons);
    }

    /** @return the cards of the blocks shown, in order. */
    List<Component> sectionCards() {
        return List.of(sections.getComponents());
    }

    /**
     * The chip of the day a request has to be answered by: red once it passed, amber
     * in its last days, plain before.
     *
     * @param request the request.
     * @param today   the day of today.
     * @return the chip.
     */
    static Chip deadline(PersonalDataRequest request, LocalDate today) {
        LocalDate by = request.answerBy();
        if (today.isAfter(by))
            return new Chip(Tone.ERROR, Messages.format("personaldata.requests.overdue", PersonalDataTexts.date(by)));
        Tone tone = ChronoUnit.DAYS.between(today, by) <= CLOSE_TO_DEADLINE_DAYS ? Tone.WARNING : Tone.NEUTRAL;
        return new Chip(tone, Messages.format("personaldata.requests.answerBy", PersonalDataTexts.date(by)));
    }

    private void paint() {
        sections.removeAll();
        carryOutButtons.clear();
        sections.add(registerSection(), "growx, wmin 0");
        List<JPanel> cards = shown.stream().map(this::card).toList();
        sections.add(Cards.section(Messages.text("personaldata.requests.pending"),
                Cards.column(cards, Messages.text("personaldata.requests.empty"))), "growx, wmin 0");
        sections.revalidate();
        sections.repaint();
    }

    /** Someone without an account, found by their NIF: their data downloaded or their erasure registered. */
    private JPanel registerSection() {
        JPanel body = new JPanel(new MigLayout("wrap 3, fillx, insets 0, hidemode 3", "[grow,fill]8[]8[]",
                "[]8[]2[]2[]"));
        body.setOpaque(false);
        body.add(Cards.hint(Messages.text("personaldata.requests.register.hint")), "span 3, growx, wmin 0");
        body.add(nifLabel, "span 3");
        body.add(nif, "growx, wmin 0");
        body.add(download);
        body.add(register);
        body.add(nifError, "span 3, growx, wmin 0");
        return Cards.section(Messages.text("personaldata.requests.register.title"), body);
    }

    private JPanel card(PendingRequest pending) {
        List<JComponent> chips = new ArrayList<>(List.of(
                new Chip(Tone.INFO, Messages.text("personaldata.right." + pending.request().getKind().name())),
                new Chip(Tone.NEUTRAL, Messages.format("personaldata.requests.asked",
                        PersonalDataTexts.moment(pending.request().getRequestedAt()))),
                deadline(pending.request(), today),
                new Chip(Tone.NEUTRAL, pending.username().orElse(Messages.text("personaldata.requests.noAccount")))));
        boolean self = pending.request().getActedBy() == pending.person().getId();
        chips.add(new Chip(Tone.NEUTRAL,
                Messages.text(self ? "personaldata.requests.self" : "personaldata.requests.onBehalf")));
        boolean nifChange = pending.request().getKind() == PersonalDataRight.CHANGE_NIF;
        List<JButton> actions = new ArrayList<>();
        if (nifChange) {
            chips.add(1, new Chip(Tone.NEUTRAL,
                    Messages.format("personaldata.requests.newNif", pending.request().getDetail())));
            JButton reject = new JButton(Messages.text("personaldata.requests.reject"));
            reject.addActionListener(event -> rejectAction.accept(pending));
            actions.add(reject);
        }
        JButton carryOut = new JButton(Messages.text(nifChange ? "personaldata.requests.apply"
                : "personaldata.requests.carryOut"));
        carryOut.setFont(carryOut.getFont().deriveFont(Font.BOLD));
        carryOut.setEnabled(pending.cannotCarryOut().isEmpty());
        carryOut.addActionListener(event -> carryOutAction.accept(pending));
        carryOutButtons.add(carryOut);
        actions.add(carryOut);
        // What keeps it from being carried out now is told under it, so nobody has to guess.
        Optional<String> why = pending.cannotCarryOut().isEmpty() ? Optional.empty()
                : Optional.of(String.join("\n", pending.cannotCarryOut().stream()
                        .map(code -> Messages.text("validation." + code)).toList()));
        return Cards.item(Messages.format("personaldata.requests.item", pending.person().getName(),
                pending.person().getSurname(), pending.person().getNif()), chips, actions, why);
    }
}
