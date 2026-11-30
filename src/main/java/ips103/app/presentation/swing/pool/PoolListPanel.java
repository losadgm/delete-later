package ips103.app.presentation.swing.pool;

import java.awt.Color;
import java.awt.Font;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.presentation.utils.i18n.FacilityNames;
import net.miginfocom.swing.MigLayout;

/** Scrollable pool rows matching the wireframe, including latest-reading status. */
public final class PoolListPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    public enum Status { UNMEASURED, ACCEPTABLE, ATTENTION }
    public record PoolRow(long id, String name, Status status) { }

    private final JLabel title = new JLabel();
    private final JLabel message = new JLabel(" ");
    private final JPanel rows = new JPanel(new MigLayout("fillx, wrap 1, insets 0", "[grow,fill]", ""));
    private List<PoolRow> pools = List.of();
    private Consumer<PoolRow> monitor = pool -> { };
    private String errorKey;
    private String errorText;

    public PoolListPanel() {
        super(new MigLayout("fill, wrap 1, insets 24", "[grow,fill]", "[]12[]8[grow,fill]"));
        title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));
        message.setForeground(new Color(180, 40, 40));
        add(title);
        add(message, "hidemode 3");
        var scroll = new JScrollPane(rows);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        add(scroll, "grow");
        retranslate();
    }

    public void setMonitorAction(Consumer<PoolRow> monitor) {
        this.monitor = monitor;
    }

    public void setPools(List<PoolRow> pools) {
        this.pools = List.copyOf(pools);
        errorKey = null;
        errorText = null;
        retranslate();
    }

    public void showFailure(String key) {
        errorKey = key;
        errorText = null;
        retranslate();
    }

    public void showError(String text) {
        errorText = text;
        errorKey = null;
        retranslate();
    }

    private void renderMessage() {
        message.setText(errorKey != null ? Messages.text(errorKey) : errorText != null ? errorText : " ");
        message.setVisible(errorKey != null || errorText != null);
    }

    public void retranslate() {
        title.setText(Messages.text("pool.list.title"));
        renderMessage();
        rows.removeAll();
        if (pools.isEmpty() && errorKey == null && errorText == null)
            rows.add(new JLabel(Messages.text("pool.list.empty")), "gap 8");
        for (PoolRow pool : pools) {
            var row = new JPanel(new MigLayout("fillx, insets 20, gap 16", "[grow,fill][250,fill][120!]", "[]"));
            row.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(210, 214, 220)));
            var name = new JLabel(FacilityNames.of(pool.name()));
            name.setFont(name.getFont().deriveFont(Font.BOLD, 18f));
            row.add(name);
            var status = new JLabel(Messages.text("pool.status." + pool.status().name()));
            if (pool.status() == Status.ATTENTION)
                status.setForeground(new Color(170, 85, 0));
            row.add(status);
            var button = new JButton(Messages.text("pool.monitor"));
            button.setName("monitor-" + pool.id());
            button.getAccessibleContext().setAccessibleName(Messages.text("pool.monitor") + " " + pool.name());
            button.addActionListener(event -> monitor.accept(pool));
            row.add(button, "growx, h 38!");
            rows.add(row, "growx");
        }
        rows.revalidate();
        rows.repaint();
    }
}
