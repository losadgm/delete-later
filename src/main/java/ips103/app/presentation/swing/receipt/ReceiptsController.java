package ips103.app.presentation.swing.receipt;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Receipt;
import ips103.app.presentation.swing.CrashDialog;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;

/** Connects the receipts window to its use cases. */
public final class ReceiptsController {
    private final CompositionRoot root;
    private final ReceiptsView view;

    /**
     * Creates the controller and shows the receipts of the current month.
     *
     * @param root composition root of the application.
     * @param view window of the receipts.
     */
    public ReceiptsController(CompositionRoot root, ReceiptsView view) {
        assert root != null : "the root cannot be null";
        assert view != null : "view cannot be null";

        this.root = root;
        this.view = view;
        YearMonth current = root.receipts.currentMonth();
        view.showRange(current, current);
        view.setRangeAction(this::reload);
        view.setGenerateAction(this::generate);
        view.setExportAction(this::export);
        reload();
    }

    /**
     * Opens the window of the receipts.
     *
     * @param chain chain of views the window belongs to.
     * @param root  composition root of the application.
     * @return the window that was opened.
     */
    public static ReceiptsView open(ViewChain chain, CompositionRoot root) {
        ReceiptsView view = new ReceiptsView(chain);
        new ReceiptsController(root, view);
        chain.attach(view, view::retranslate);
        view.setVisible(true);
        return view;
    }

    /** Shows the receipts of the months chosen, without the notice of an earlier generation. */
    void reload() {
        try {
            view.showReceipts(root.receipts.list(view.selectedFrom(), view.selectedTo()));
            view.hideNotice();
        } catch (BusinessException error) {
            view.showError(messageOf(error));
        } catch (UnexpectedException fatal) {
            view.dispose();
            CrashDialog.show(fatal);
        }
    }

    /** Generates the receipts of every month chosen. */
    void generate() {
        try {
            YearMonth from = view.selectedFrom();
            YearMonth to = view.selectedTo();
            List<Receipt> generated = root.receipts.generate(from, to);
            view.showReceipts(root.receipts.list(from, to));
            view.showGenerated(generated.size());
        } catch (BusinessException error) {
            view.showError(messageOf(error));
        } catch (UnexpectedException fatal) {
            view.dispose();
            CrashDialog.show(fatal);
        }
    }

    /** Saves only the receipts of the right list in the file for the bank. */
    void export() {
        try {
            List<Receipt> receipts = view.receiptsToExport();
            Optional<Path> target = view
                    .chooseFile("receipts-" + view.selectedFrom() + "_" + view.selectedTo() + ".xml");
            if (target.isEmpty())
                return;
            Files.writeString(target.get(), root.receipts.exportForBank(receipts), StandardCharsets.UTF_8);
            view.showInfo(Messages.format("receipts.export.done", target.get().toString()));
        } catch (IOException error) {
            view.showError(Messages.text("receipts.export.error"));
        } catch (UnexpectedException fatal) {
            view.dispose();
            CrashDialog.show(fatal);
        }
    }

    private static String messageOf(BusinessException error) {
        return error.validation()
                .map(validation -> validation.errors().stream()
                        .map(rule -> Messages.text("validation." + rule.code()))
                        .collect(Collectors.joining("\n")))
                .orElse(error.getMessage());
    }
}