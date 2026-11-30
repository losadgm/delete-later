package ips103.app.presentation.swing.availability;

import java.awt.Window;
import java.awt.event.KeyEvent;
import java.time.format.DateTimeFormatter;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;

import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.availability.EmployeeAvailability;
import ips103.app.service.availability.EmployeeDetails;
import net.miginfocom.swing.MigLayout;

/** Modal dialog with the details of one employee for the range checked. */
public final class EmployeeDetailsDialog extends JDialog {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm");

    private EmployeeDetailsDialog(Window owner, EmployeeDetails details) {
        super(owner, ModalityType.APPLICATION_MODAL);
        EmployeeAvailability availability = details.availability();
        setTitle(Messages.text("availability.detail.title"));

        String name = availability.employee().getName() + " " + availability.employee().getSurname();
        JLabel heading = new JLabel(name);
        heading.setFont(heading.getFont().deriveFont(java.awt.Font.BOLD, 16f));

        String shift = availability.shift() == null ? "\u2014"
                : availability.shift().getStart().format(HOUR) + " \u2013 "
                        + availability.shift().getEnd().format(HOUR);
        String status = AvailabilityTable.symbol(availability.status()) + "  "
                + Messages.text("availability.status." + availability.status().name());
        String none = Messages.text("availability.detail.none");

        JLabel statusValue = new JLabel(status);
        statusValue.setForeground(AvailabilityTable.color(availability.status()));

        JButton close = new JButton(Messages.text("availability.close"));
        close.setMnemonic(KeyEvent.VK_C);
        close.addActionListener(event -> dispose());

        JPanel content = new JPanel(new MigLayout("wrap 2, insets 16 20 16 20", "[]16[grow]", "[]12[]4[]4[]4[]4[]4[]16[]"));
        content.add(heading, "span 2");
        content.add(new JLabel(Messages.text("availability.detail.email")));
        content.add(new JLabel(availability.employee().getEmail()));
        content.add(new JLabel(Messages.text("availability.detail.team")));
        content.add(new JLabel(details.teamName() == null ? none : details.teamName()));
        content.add(new JLabel(Messages.text("availability.detail.facilities")));
        content.add(new JLabel(details.facilityNames().isEmpty() ? none : String.join(", ", details.facilityNames())));
        content.add(new JLabel(Messages.text("availability.detail.shift")));
        content.add(new JLabel(shift));
        content.add(new JLabel(Messages.text("availability.detail.status")));
        content.add(statusValue);
        content.add(new JLabel(Messages.text("availability.detail.tickets")));
        content.add(new JLabel(String.valueOf(details.openTickets())));
        content.add(close, "span 2, tag ok");

        getRootPane().setDefaultButton(close);
        getRootPane().registerKeyboardAction(event -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        setContentPane(content);
        pack();
        setLocationRelativeTo(owner);
    }

    /** Shows the dialog and waits until the administrator closes it. */
    public static void show(Window owner, EmployeeDetails details) {
        new EmployeeDetailsDialog(owner, details).setVisible(true);
    }
}