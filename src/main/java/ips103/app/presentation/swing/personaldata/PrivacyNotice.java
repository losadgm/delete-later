package ips103.app.presentation.swing.personaldata;

import java.awt.Dimension;
import java.awt.Font;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

import ips103.app.presentation.utils.i18n.Messages;
import net.miginfocom.swing.MigLayout;

/**
 * The privacy notice where personal data are collected or shown: who processes
 * them and why, with the whole notice a click away.
 */
public final class PrivacyNotice extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final int WIDTH = 520;
    private static final int VISIBLE_HEIGHT = 440;

    /** Who the notice speaks to, which decides what its summary says. */
    public enum Audience {
        /** An employee being registered or edited: their data serve the employment. */
        EMPLOYEE,
        /** The person signed in, looking at their own data. */
        PERSON
    }

    /**
     * A part of the whole notice.
     *
     * @param title what it tells.
     * @param text  the part itself.
     */
    record Part(String title, String text) {
    }

    private final Audience audience;
    private final transient PrivacyContact contact;
    private final Cards.Banner summary = new Cards.Banner(Cards.Tone.INFO);
    private final JButton more = new JButton();

    /**
     * Creates the notice with the controller and the contact of the configuration.
     *
     * @param audience who the notice speaks to.
     */
    public PrivacyNotice(Audience audience) {
        this(audience, PrivacyContact.configured());
    }

    /**
     * Creates the notice.
     *
     * @param audience who the notice speaks to.
     * @param contact  who answers for the data.
     */
    public PrivacyNotice(Audience audience, PrivacyContact contact) {
        super(new MigLayout("insets 0, fillx", "[grow,fill]8[]", "[]"));
        assert audience != null && contact != null : "the audience and the contact cannot be null";
        this.audience = audience;
        this.contact = contact;
        setOpaque(false);
        add(summary, "growx, wmin 0");
        add(more, "aligny center");
        more.addActionListener(event -> showWhole());
        retranslate();
    }

    /** Applies the texts of the language in use. */
    public void retranslate() {
        summary.show(summaryOf(audience, contact));
        more.setText(Messages.text("privacy.notice.more"));
    }

    /**
     * The summary of the notice in the language in use.
     *
     * @param audience who it speaks to.
     * @param contact  who answers for the data.
     * @return the summary.
     */
    static String summaryOf(Audience audience, PrivacyContact contact) {
        return Messages.format("privacy.notice." + audience.name(), contact.controller(), contact.contact());
    }

    /**
     * The whole notice in the language in use: who answers for the data, what for,
     * on what basis, whether they must be given, who sees them, how long they are
     * kept, the rights of the person, who exercises those of a minor and where to
     * complain.
     *
     * @param contact who answers for the data.
     * @return its parts, in the order they are read.
     */
    static List<Part> partsOf(PrivacyContact contact) {
        return List.of(
                part("controller", contact.controller(), contact.contact()),
                part("purposes"),
                part("basis"),
                part("obligation"),
                part("recipients"),
                part("retention"),
                part("rights", contact.contact()),
                part("minors", contact.contact()),
                part("complaint"));
    }

    private static Part part(String name, Object... args) {
        return new Part(Messages.text("privacy.part." + name + ".title"),
                Messages.format("privacy.part." + name, args));
    }

    /** Shows the whole notice, part by part; it scrolls when it is longer than the window. */
    private void showWhole() {
        Cards.Column body = new Cards.Column(new MigLayout("wrap 1, fillx, insets 0 0 0 8", "[grow,fill]", "[]"));
        body.setOpaque(false);
        String gap = "";
        for (Part part : partsOf(contact)) {
            JLabel title = new JLabel(part.title());
            title.setFont(title.getFont().deriveFont(Font.BOLD));
            body.add(title, "growx" + gap);
            JTextArea text = Cards.wrapped(part.text());
            body.add(text, "growx, wmin 0, gaptop 4");
            gap = ", gaptop 12";
        }
        // The texts wrap at the width of the window, so its height is known before it is shown.
        body.setSize(WIDTH, Short.MAX_VALUE);
        body.doLayout();
        JScrollPane scroll = new JScrollPane(body);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setPreferredSize(new Dimension(WIDTH, Math.min(body.getPreferredSize().height, VISIBLE_HEIGHT)));
        JOptionPane.showMessageDialog(this, scroll, Messages.text("privacy.title"), JOptionPane.PLAIN_MESSAGE);
    }
}
