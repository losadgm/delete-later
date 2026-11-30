package ips103.app.presentation.swing.ticket;

import java.awt.Color;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;

import net.miginfocom.swing.MigLayout;

/**
 * Colored notice shown above the content of a window: amber when somebody is
 * waiting for the user, blue to inform and red for errors. It is hidden while
 * it has nothing to say.
 */
public final class Notice extends JPanel {
    private static final long serialVersionUID = 1L;

    /** Meaning of the notice, which gives its colors. */
    public enum Kind {
        WARNING(TicketTexts.WARNING_BACKGROUND, TicketTexts.WARNING_TEXT, new Color(0xE3B35C)),
        INFO(TicketTexts.INFO_BACKGROUND, TicketTexts.INFO_TEXT, new Color(0x9DBCE6)),
        ERROR(TicketTexts.ERROR_BACKGROUND, TicketTexts.ERROR_TEXT, new Color(0xE7A29C));

        private final Color background;
        private final Color text;
        private final Color border;

        Kind(Color background, Color text, Color border) {
            this.background = background;
            this.text = text;
            this.border = border;
        }
    }

    private final JLabel message = new JLabel();

    /**
     * Creates a hidden notice.
     *
     * @param kind meaning of the notice.
     */
    public Notice(Kind kind) {
        super(new MigLayout("insets 8 12 8 12, fillx", "[grow,fill]"));
        assert kind != null : "the kind cannot be null";

        setBackground(kind.background);
        setBorder(BorderFactory.createLineBorder(kind.border));
        message.setForeground(kind.text);
        add(message, "growx, wmin 0");
        setVisible(false);
    }

    /**
     * Shows the notice with a text, or hides it.
     *
     * @param title first part of the text, in bold; may be empty.
     * @param text  rest of the text; may be empty.
     */
    public void show(String title, String text) {
        boolean empty = (title == null || title.isBlank()) && (text == null || text.isBlank());
        if (empty) {
            hideNotice();
            return;
        }
        StringBuilder html = new StringBuilder("<html>");
        if (title != null && !title.isBlank())
            html.append("<b>").append(escape(title)).append("</b> ");
        if (text != null && !text.isBlank())
            html.append(escape(text));
        message.setText(html.append("</html>").toString());
        setVisible(true);
    }

    /** Hides the notice. */
    public void hideNotice() {
        message.setText("");
        setVisible(false);
    }

    /** @return the text shown, without its markup (for tests). */
    public String plainText() {
        return message.getText().replaceAll("<[^>]+>", "").strip();
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}