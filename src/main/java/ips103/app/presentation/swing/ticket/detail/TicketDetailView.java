package ips103.app.presentation.swing.ticket.detail;

import java.awt.Dimension;

import javax.swing.JDialog;

import ips103.app.presentation.swing.core.ViewChain;

/**
 * Window with the detail of a ticket, the same for its author and its
 * assignee. Everything it shows lives in a {@link TicketDetailPanel}; this
 * window only holds it, gives it its title and closes when the panel asks.
 */
public class TicketDetailView extends JDialog {
    private static final long serialVersionUID = 1L;
    private static final int DEFAULT_WIDTH = 1100;
    private static final int DEFAULT_HEIGHT = 780;

    private final TicketDetailPanel panel;

    /**
     * Creates the window. It is modal and belongs to the window on top of the
     * chain (the list of tickets).
     *
     * @param chain chain of views the window belongs to.
     * @param model state of the window.
     */
    public TicketDetailView(ViewChain chain, TicketDetailViewModel model) {
        super(chain.current().orElse(null), ModalityType.APPLICATION_MODAL);
        assert model != null : "model cannot be null";

        panel = new TicketDetailPanel(model, false);
        panel.setCloseAction(this::dispose);
        panel.setTitleListener(this::setTitle);

        setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        setContentPane(panel);
        setSize(DEFAULT_WIDTH, DEFAULT_HEIGHT);
        setMinimumSize(new Dimension(820, 600));
        setLocationRelativeTo(getOwner());
        retranslate();
    }

    /** @return the panel with the detail of the ticket. */
    public TicketDetailPanel panel() {
        return panel;
    }

    /** Applies the texts of the language in use. */
    public void retranslate() {
        panel.retranslate();
    }
}