package ips103.app.presentation.swing.pass;

import ips103.app.presentation.utils.i18n.Messages;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.swing.*;
import ips103.app.domain.value.PassBundle;
import ips103.app.domain.value.PassCart;
import ips103.app.domain.value.PassPaymentMethod;
import ips103.app.domain.value.PassQuote.Discount;
import ips103.app.service.pass.PassService.PassHistory;
import net.miginfocom.swing.MigLayout;

/** Headless-testable screen content; no service calls or pricing rules in widgets. */
public final class PassesPanel extends JPanel implements Scrollable {
    private static final long serialVersionUID = 1L;
    private final PassesViewModel model = new PassesViewModel();
    private final JLabel title = new JLabel();
    private final JLabel buyTitle = new JLabel();
    private final JLabel facilityLabel = new JLabel();
    final JComboBox<PassesViewModel.FacilityChoice> facility = new JComboBox<>();
    final JButton reloadFacilities = new JButton();
    final JTextArea facilityStatus = textArea();
    private List<PassesViewModel.FacilityChoice> displayedFacilities;
    private final List<JLabel> cardTitles = new ArrayList<>();
    private final List<JLabel> prices = new ArrayList<>();
    private final List<JLabel> perUse = new ArrayList<>();
    private final List<JLabel> quantityLabels = new ArrayList<>();
    final List<JSpinner> quantities = new ArrayList<>();
    final JComboBox<PassPaymentMethod> payment = new JComboBox<>();
    private final JLabel paymentLabel = new JLabel();
    private final JLabel demo = new JLabel();
    private final JLabel noExpiry = new JLabel();
    final JButton buy = new JButton();
    final JButton refresh = new JButton();
    final JTextArea summary = textArea();
    final JTextArea status = textArea();
    final JTextArea historyStatus = textArea();
    private final JLabel historyTitle = new JLabel();
    final JTextArea balance = textArea();
    private final JTextArea note = textArea();
    final PassHistoryTableModel historyModel = new PassHistoryTableModel();
    private PassHistory history;
    private boolean writing;
    private Runnable buyAction = () -> { };

    public PassesPanel() {
        super(new MigLayout("insets 20, fillx, wrap 1", "[grow,fill,0::]", ""));
        title.setFont(title.getFont().deriveFont(Font.BOLD, 26f));
        buyTitle.setFont(buyTitle.getFont().deriveFont(Font.BOLD, 18f));
        add(title);
        add(buyTitle, "gaptop 8");
        var facilityPanel = new JPanel(new MigLayout("insets 0, fillx, wrap 1", "[grow,fill,0::]", ""));
        facilityLabel.setLabelFor(facility);
        facilityLabel.setDisplayedMnemonic(KeyEvent.VK_F);
        facility.setEditable(false);
        facility.setMaximumRowCount(10);
        facility.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;
            @Override public java.awt.Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
                return super.getListCellRendererComponent(list,
                        value == null ? Messages.text("passes.selectFacility") : value.toString(), index, selected, focus);
            }
        });
        facility.setKeySelectionManager(new FacilityKeySelection());
        var facilityControls = new JPanel(new java.awt.BorderLayout(12, 0));
        facilityControls.add(facility, java.awt.BorderLayout.CENTER);
        facilityControls.add(reloadFacilities, java.awt.BorderLayout.EAST);
        facilityPanel.add(facilityLabel);
        facilityPanel.add(facilityControls, "hmin 32");
        facilityPanel.add(facilityStatus, "hidemode 3");
        add(facilityPanel, "gaptop 8");
        var cards = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill,0::,sg card][grow,fill,0::,sg card][grow,fill,0::,sg card]", "[fill]"));
        for (int index = 0; index < 3; index++) {
            var card = new JPanel(new MigLayout("insets 14, wrap 1, fillx", "[grow,fill,0::]", ""));
            card.setBorder(BorderFactory.createEtchedBorder());
            var heading = new JLabel();
            heading.setFont(heading.getFont().deriveFont(Font.BOLD, 20f));
            var price = new JLabel();
            price.setFont(price.getFont().deriveFont(Font.BOLD, 17f));
            var unit = new JLabel();
            var label = new JLabel();
            var spinner = new JSpinner(new SpinnerNumberModel(0, 0, PassCart.MAX_BUNDLES, 1));
            spinner.setEditor(new JSpinner.NumberEditor(spinner, "0"));
            label.setLabelFor(spinner);
            label.setDisplayedMnemonic(KeyEvent.VK_1 + index);
            cardTitles.add(heading); prices.add(price); perUse.add(unit); quantityLabels.add(label); quantities.add(spinner);
            card.add(heading); card.add(price); card.add(unit); card.add(label, "gaptop 8"); card.add(spinner);
            cards.add(card);
        }
        add(cards, "gaptop 8");
        var purchase = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill,0::,sg purchase]20[grow,fill,0::,sg purchase]", "[fill]"));
        var paymentPanel = new JPanel(new MigLayout("insets 10, fillx, wrap 1", "[grow,fill,0::]", ""));
        payment.addItem(null); payment.addItem(PassPaymentMethod.CARD); payment.addItem(PassPaymentMethod.CASH);
        payment.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;
            @Override public java.awt.Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
                String text = value == null ? Messages.text("passes.selectPayment")
                        : value == PassPaymentMethod.CARD ? Messages.text("passes.card") : Messages.text("passes.cash");
                return super.getListCellRendererComponent(list, text, index, selected, focus);
            }
        });
        paymentLabel.setLabelFor(payment); paymentLabel.setDisplayedMnemonic(KeyEvent.VK_P);
        paymentPanel.add(paymentLabel); paymentPanel.add(payment); paymentPanel.add(demo, "gaptop 10"); paymentPanel.add(noExpiry);
        buy.setMnemonic(KeyEvent.VK_B);
        paymentPanel.add(buy, "gaptop 12");
        purchase.add(paymentPanel);
        var quotePanel = new JPanel(new MigLayout("insets 10, fill", "[grow,fill,0::]", "[grow,fill]"));
        quotePanel.setBorder(BorderFactory.createEtchedBorder());
        quotePanel.add(summary);
        purchase.add(quotePanel);
        add(purchase, "gaptop 12");
        add(status, "hidemode 3");
        var historyHeader = new JPanel(new MigLayout("insets 0, fillx", "[grow,0::]12[]", "[]"));
        historyTitle.setFont(historyTitle.getFont().deriveFont(Font.BOLD, 18f));
        historyHeader.add(historyTitle); historyHeader.add(refresh);
        refresh.setMnemonic(KeyEvent.VK_R);
        add(historyHeader, "gaptop 16");
        add(balance);
        JTable table = new JTable(historyModel);
        table.setFillsViewportHeight(true); table.setRowHeight(28);
        table.getTableHeader().setReorderingAllowed(false);
        table.setPreferredScrollableViewportSize(new Dimension(720, 160));
        var historyScroll = new JScrollPane(table);
        historyScroll.setColumnHeaderView(table.getTableHeader());
        add(historyScroll, "growx, h 160:200:");
        add(historyStatus, "hidemode 3");
        add(note, "gaptop 4");
        buy.addActionListener(event -> {
            if (commitQuantities()) buyAction.run();
        });
        retranslate();
    }
    public PassesViewModel model() { return model; }
    @Override public Dimension getPreferredScrollableViewportSize() { return new Dimension(940, 780); }
    @Override public int getScrollableUnitIncrement(java.awt.Rectangle visible, int orientation, int direction) { return 20; }
    @Override public int getScrollableBlockIncrement(java.awt.Rectangle visible, int orientation, int direction) {
        return Math.max(20, (orientation == SwingConstants.VERTICAL ? visible.height : visible.width) - 20);
    }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
    void setActions(BiConsumer<Integer, Integer> changed, Consumer<PassPaymentMethod> method,
            java.util.function.LongConsumer selectedFacility, Runnable loadFacilities, Runnable buy, Runnable refresh) {
        for (int i = 0; i < quantities.size(); i++) {
            final int index = i;
            quantities.get(i).addChangeListener(event -> { if (!writing) changed.accept(index, (Integer) quantities.get(index).getValue()); });
        }
        payment.addActionListener(event -> { if (!writing) method.accept((PassPaymentMethod) payment.getSelectedItem()); });
        facility.addActionListener(event -> {
            if (!writing) {
                var choice = (PassesViewModel.FacilityChoice) facility.getSelectedItem();
                selectedFacility.accept(choice == null ? 0 : choice.id());
            }
        });
        reloadFacilities.addActionListener(event -> loadFacilities.run());
        buyAction = buy;
        this.refresh.addActionListener(event -> refresh.run());
    }
    private boolean commitQuantities() {
        try {
            for (JSpinner spinner : quantities) spinner.commitEdit();
            return true;
        } catch (java.text.ParseException error) {
            model.error = () -> Messages.format("passes.invalidQuantity", PassCart.MAX_BUNDLES);
            render();
            return false;
        }
    }
    public void retranslate() {
        title.setText(Messages.text("passes.title"));
        buyTitle.setText(Messages.text("passes.buyTitle"));
        facilityLabel.setText(Messages.text("passes.facility"));
        facility.getAccessibleContext().setAccessibleName(Messages.text("passes.facility"));
        facility.setToolTipText(Messages.text("passes.facilityHint"));
        facility.getAccessibleContext().setAccessibleDescription(Messages.text("passes.facilityHint"));
        reloadFacilities.setText(Messages.text("passes.reloadFacilities"));
        var bundles = PassBundle.values();
        for (int i = 0; i < bundles.length; i++) {
            cardTitles.get(i).setText(Messages.format("passes.bundle", bundles[i].uses()));
            prices.get(i).setText(PassTexts.money(bundles[i].priceCents()));
            int unitCents = java.math.BigDecimal.valueOf(bundles[i].priceCents())
                    .divide(java.math.BigDecimal.valueOf(bundles[i].uses()), 0, java.math.RoundingMode.HALF_UP).intValueExact();
            perUse.get(i).setText(Messages.format(bundles[i].uses() == 15 ? "passes.approxPerUse" : "passes.perUse", PassTexts.money(unitCents)));
            quantityLabels.get(i).setText(Messages.text("passes.quantity"));
            quantities.get(i).getAccessibleContext().setAccessibleName(Messages.format("passes.quantityFor", bundles[i].uses()));
        }
        paymentLabel.setText(Messages.text("passes.payment"));
        demo.setText(Messages.text("passes.demo"));
        noExpiry.setText(Messages.text("passes.noExpiry"));
        historyTitle.setText(Messages.text("passes.history"));
        note.setText(Messages.text("passes.fifo"));
        historyModel.retranslate();
        render();
    }
    void showHistory(PassHistory history) { this.history = history; historyModel.show(history.passes(), history.facilityNames()); }
    void clearHistory() { historyModel.show(List.of(), java.util.Map.of()); history = null; }
    void render() {
        writing = true;
        try {
            if (!model.facilities.equals(displayedFacilities)) {
                facility.removeAllItems();
                facility.addItem(null);
                model.facilities.forEach(facility::addItem);
                displayedFacilities = model.facilities;
            }
            facility.setSelectedItem(model.selectedFacility());
            facility.setEnabled(model.editable() && !model.loadingFacilities && !model.facilities.isEmpty());
            reloadFacilities.setEnabled(model.editable() && !model.loadingFacilities);
            for (int i = 0; i < quantities.size(); i++) {
                if (!quantities.get(i).getValue().equals(model.quantities[i])) quantities.get(i).setValue(model.quantities[i]);
                quantities.get(i).setEnabled(model.editable());
            }
            payment.setSelectedItem(model.method); payment.setEnabled(model.editable());
        } finally { writing = false; }
        buy.setEnabled(model.canBuy());
        buy.setText(model.buying ? Messages.text("passes.buying") : model.pending != null
                ? Messages.text("passes.retry") : Messages.text("passes.buy"));
        refresh.setText(model.loadingHistory ? Messages.text("passes.loading") : Messages.text("passes.refresh"));
        refresh.setEnabled(!model.blocked && !model.buying && !model.loadingHistory);
        balance.setText(history == null ? Messages.text("passes.balanceUnknown")
                : Messages.format("passes.balance", history.usesLeft())
                + (model.selectedFacility() == null ? "" : "\n" + Messages.format("passes.facilityBalance",
                        model.selectedFacility(), history.usesLeftAt(model.facilityId))));
        summary.setText(summaryText());
        String success = model.success == null ? "" : Messages.format("passes.success", PassTexts.money(model.success.totalCents()), model.success.totalUses());
        if (model.success != null && model.successFacility != null)
            success += "\n" + Messages.format("passes.facilitySummary", model.successFacility);
        status.setText(success + (!success.isEmpty() && !model.error.get().isEmpty() ? "\n" : "") + model.error.get());
        status.setVisible(!status.getText().isEmpty());
        historyStatus.setText(!model.historyError.get().isEmpty() ? model.historyError.get()
                : history != null && historyModel.getRowCount() == 0 ? Messages.text("passes.emptyHistory") : "");
        historyStatus.setVisible(!historyStatus.getText().isEmpty());
        facilityStatus.setText(model.blocked ? "" : model.loadingFacilities ? Messages.text("passes.facilitiesLoading")
                : !model.facilityError.get().isEmpty() ? model.facilityError.get()
                : model.facilitiesLoaded && model.facilities.isEmpty() ? Messages.text("passes.facilitiesEmpty")
                : Messages.text("passes.facilityHint"));
        facilityStatus.setVisible(!facilityStatus.getText().isEmpty());
        revalidate(); repaint();
    }
    private String summaryText() {
        var selected = model.selectedFacility();
        if (selected == null) return Messages.text("passes.selectFacility");
        String prefix = Messages.format("passes.facilitySummary", selected) + "\n";
        if (model.quoting) return prefix + Messages.text("passes.quoting");
        var quote = model.quote;
        if (quote == null) return prefix + Messages.text("passes.emptyCart");
        return prefix + Messages.format("passes.bundleCount", quote.bundleCount(), quote.totalUses()) + "\n"
                + Messages.format("passes.subtotal", PassTexts.money(quote.subtotalCents())) + "\n"
                + discount("volume", quote.volumeDiscount()) + "\n"
                + discount("member", quote.memberDiscount()) + "\n"
                + discount("family", quote.familyDiscount()) + "\n\n"
                + Messages.format("passes.total", PassTexts.money(quote.totalCents()));
    }
    private static String discount(String key, Discount discount) {
        return Messages.format("passes.discount", Messages.text("passes." + key), discount.percent(), PassTexts.money(discount.amountCents()));
    }
    /** Native dropdown navigation with the team screen's accent-insensitive matching. */
    private final class FacilityKeySelection implements JComboBox.KeySelectionManager {
        private String prefix = "";
        private long lastKey;
        @Override public int selectionForKey(char key, ComboBoxModel<?> choices) {
            if (Character.isISOControl(key)) return -1;
            long now = System.nanoTime();
            String letter = normalized(String.valueOf(key));
            prefix = now - lastKey > 1_000_000_000L || prefix.equals(letter) ? letter : prefix + letter;
            lastKey = now;
            int start = Math.max(0, facility.getSelectedIndex() + (prefix.length() == 1 ? 1 : 0));
            for (int offset = 0; offset < choices.getSize(); offset++) {
                int index = (start + offset) % choices.getSize();
                Object choice = choices.getElementAt(index);
                if (choice != null && normalized(choice.toString()).startsWith(prefix)) return index;
            }
            return -1;
        }
        private String normalized(String value) {
            return java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD)
                    .replaceAll("\\p{M}+", "").toLowerCase(java.util.Locale.ROOT);
        }
    }
    private static JTextArea textArea() {
        var area = new JTextArea();
        area.setEditable(false); area.setLineWrap(true); area.setWrapStyleWord(true); area.setOpaque(false);
        area.setFont(UIManager.getFont("Label.font"));
        return area;
    }
}
