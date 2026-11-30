package ips103.app.presentation.swing.personaldata;

import java.awt.Window;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import javax.swing.JOptionPane;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import ips103.app.CompositionRoot;
import ips103.app.domain.validation.ValidationError;
import ips103.app.presentation.swing.core.AccessGate;
import ips103.app.presentation.swing.core.ErrorTexts;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;
import ips103.app.service.personaldata.PersonalDataService.Correction;
import ips103.app.service.personaldata.PersonalDataService.PersonalData;

/**
 * Controller of the data the club keeps about the person signed in: reads them when
 * the window opens and whenever the person asks again.
 */
public final class MyDataController {
    private static final Logger LOG = LoggerFactory.getLogger(MyDataController.class);

    private final CompositionRoot root;
    private final MyDataPanel panel;
    private final long personId;
    private Optional<PersonalData> read = Optional.empty();

    /**
     * Wires the panel of a person to the use cases.
     *
     * @param root     composition root of the application.
     * @param panel    the panel to control.
     * @param personId the person signed in.
     */
    MyDataController(CompositionRoot root, MyDataPanel panel, long personId) {
        assert root != null && panel != null : "the dependencies cannot be null";
        assert personId > 0 : "person id must be positive: " + personId;
        this.root = root;
        this.panel = panel;
        this.personId = personId;
        panel.setRefreshAction(this::refresh);
    }

    /**
     * Opens the data of the person signed in, or tells the session it may not see
     * them.
     *
     * @param chain chain of views the window belongs to.
     * @param root  composition root of the application.
     * @return the window that was opened, empty when the session may not see it.
     */
    public static Optional<MyDataView> open(ViewChain chain, CompositionRoot root) {
        MyDataPanel panel = new MyDataPanel();
        MyDataView view = new MyDataView(chain, panel);
        Optional<Long> personId = root.session.personId();
        if (!AccessGate.allows(AccessGate.parentOf(chain, view), root, "personaldata.title",
                Permission.VIEW_OWN_DATA) || personId.isEmpty()) {
            view.dispose();
            return Optional.empty();
        }
        MyDataController controller = new MyDataController(root, panel, personId.get());
        panel.setEraseAction(() -> controller.askToErase(view));
        panel.setCorrectAction(() -> controller.askToCorrect(view));
        panel.setFindableAction(controller::setFindable);
        panel.setDownloadAction(() -> {
            String name = Messages.format("personaldata.download.file", LocalDate.now(root.clock).toString());
            Optional<Path> target = view.chooseFile(name);
            if (target.isPresent() && controller.download(target.get()))
                JOptionPane.showMessageDialog(view, Messages.format("personaldata.download.done",
                        target.get().toString()), Messages.text("personaldata.download.title"),
                        JOptionPane.INFORMATION_MESSAGE);
        });
        controller.refresh();
        chain.attach(view, view::retranslate);
        view.setVisible(true);
        return Optional.of(view);
    }

    /**
     * Asks the person to confirm with their username, and sends the request.
     *
     * @param owner window the question is shown over.
     */
    private void askToErase(Window owner) {
        String username = root.session.principal().map(principal -> principal.user().getUsername()).orElse("");
        EraseDialog dialog = new EraseDialog(owner, username);
        dialog.setConfirmAction(typed -> {
            if (requestErasure(typed, dialog::showError)) {
                dialog.dispose();
                JOptionPane.showMessageDialog(owner, Messages.text("personaldata.erase.done"),
                        Messages.text("personaldata.erase.title"), JOptionPane.INFORMATION_MESSAGE);
                refresh();
            }
        });
        dialog.setVisible(true);
    }

    /**
     * Asks the administrator to erase the data of the person.
     *
     * @param typed     what the person typed to confirm.
     * @param showError tells why the request was refused.
     * @return {@code true} once the request is sent.
     */
    boolean requestErasure(String typed, Consumer<String> showError) {
        try {
            root.personalData.requestErasure(personId, typed);
        } catch (BusinessException error) {
            showError.accept(ErrorTexts.of(error));
            return false;
        } catch (UnexpectedException failure) {
            LOG.error("Cannot ask to erase the data of person {}", personId, failure);
            showError.accept(Messages.text("personaldata.erase.error"));
            return false;
        }
        return true;
    }

    /**
     * Lets the person correct their data as last read, and saves them.
     *
     * @param owner window the form is shown over.
     */
    private void askToCorrect(Window owner) {
        if (read.isEmpty())
            return;
        CorrectDialog dialog = new CorrectDialog(owner, read.get().person());
        dialog.setSaveAction(correction -> {
            boolean newNif = !correction.trimmed().nif().equals(read.get().person().getNif());
            if (correct(correction, dialog::showError, dialog::showError)) {
                dialog.dispose();
                JOptionPane.showMessageDialog(owner,
                        Messages.text(newNif ? "personaldata.correct.doneWithNif" : "personaldata.correct.done"),
                        Messages.text("personaldata.correct.title"), JOptionPane.INFORMATION_MESSAGE);
                refresh();
            }
        });
        dialog.setVisible(true);
    }

    /**
     * Saves the data as the person corrected them.
     *
     * @param correction     the data as typed.
     * @param showFieldError tells under a field why it was refused: the property
     *                       and the text.
     * @param showError      tells why the correction could not be saved.
     * @return {@code true} once the data are saved.
     */
    boolean correct(Correction correction, BiConsumer<String, String> showFieldError, Consumer<String> showError) {
        try {
            root.personalData.correct(personId, correction);
        } catch (BusinessException error) {
            if (error.validation().isEmpty())
                showError.accept(ErrorTexts.of(error));
            else
                for (ValidationError rule : error.validation().get().errors())
                    showFieldError.accept(rule.property(), Messages.text("validation." + rule.code()));
            return false;
        } catch (UnexpectedException failure) {
            LOG.error("Cannot correct the data of person {}", personId, failure);
            showError.accept(Messages.text("personaldata.correct.error"));
            return false;
        }
        return true;
    }

    /**
     * Saves everything the club holds about the person in a file, and reads the data
     * again so the download shows among the requests.
     *
     * @param target the file to write.
     * @return {@code true} once the file is written.
     */
    boolean download(Path target) {
        try {
            Files.write(target, root.personalData.export(personId));
        } catch (BusinessException error) {
            panel.showError(ErrorTexts.of(error));
            return false;
        } catch (UnexpectedException | IOException failure) {
            LOG.error("Cannot save the data of person {} in {}", personId, target, failure);
            panel.showError(Messages.text("personaldata.download.error"));
            return false;
        }
        refresh();
        return true;
    }

    /**
     * Lets other members find the person, or stops them, and reads the data again;
     * when it cannot be saved the box goes back to what is stored.
     *
     * @param findable whether other members may find the person.
     */
    void setFindable(boolean findable) {
        try {
            root.personalData.setFindable(personId, findable);
        } catch (BusinessException error) {
            panel.showError(ErrorTexts.of(error));
            read.ifPresent(panel::showData);
            return;
        } catch (UnexpectedException failure) {
            LOG.error("Cannot change whether person {} can be found", personId, failure);
            read.ifPresent(panel::showData);
            panel.showError(Messages.text("personaldata.findable.error"));
            return;
        }
        refresh();
    }

    /** Reads the data of the person again, which the club records as an access. */
    void refresh() {
        try {
            PersonalData data = root.personalData.myData(personId);
            read = Optional.of(data);
            panel.showData(data);
        } catch (BusinessException error) {
            panel.showError(ErrorTexts.of(error));
        } catch (UnexpectedException failure) {
            LOG.error("Cannot read the data of person {}", personId, failure);
            panel.showError(Messages.text("personaldata.error.load"));
        }
    }
}
