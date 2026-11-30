package ips103.app.presentation.swing.personaldata;

import java.awt.Component;
import java.io.File;
import java.nio.file.Path;
import java.util.Optional;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;

import ips103.app.presentation.utils.i18n.Messages;

/** Asks where to save the data of a person, with the file manager of the system. */
final class DownloadChooser {
    private DownloadChooser() {
    }

    /**
     * Asks for the file, and whether to replace it when it already exists.
     *
     * @param owner         window the question is shown over.
     * @param title         what the question says it is for.
     * @param suggestedName name of the file offered.
     * @return the file chosen, empty if the person cancels or keeps a file that exists.
     */
    static Optional<Path> choose(Component owner, String title, String suggestedName) {
        assert owner != null && title != null && suggestedName != null
                : "the window, the title and the name cannot be null";
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(title);
        chooser.setSelectedFile(new File(suggestedName));
        if (chooser.showSaveDialog(owner) != JFileChooser.APPROVE_OPTION)
            return Optional.empty();
        File file = chooser.getSelectedFile();
        if (file.exists() && JOptionPane.showConfirmDialog(owner,
                Messages.format("personaldata.download.overwrite", file.getName()), title,
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION)
            return Optional.empty();
        return Optional.of(file.toPath());
    }
}
