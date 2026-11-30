package ips103.app.presentation.swing.core;

import java.util.Locale;

import javax.swing.ButtonGroup;
import javax.swing.JMenu;
import javax.swing.JRadioButtonMenuItem;

import ips103.app.presentation.utils.i18n.Messages;

/**
 * The "View" menu of a window: it changes the language of the whole
 * application,
 * so every open window is retranslated at once.
 */
public final class ViewMenu extends JMenu {
    private static final long serialVersionUID = 1L;
    private static final Locale SPANISH = Locale.forLanguageTag("es");

    private final JMenu language = new JMenu();
    private final JRadioButtonMenuItem english = new JRadioButtonMenuItem();
    private final JRadioButtonMenuItem spanish = new JRadioButtonMenuItem();

    /**
     * Creates the menu.
     *
     * @param chain chain of views, so the change of language reaches every window.
     */
    public ViewMenu(ViewChain chain) {
        assert chain != null : "the chain cannot be null";

        ButtonGroup group = new ButtonGroup();
        group.add(english);
        group.add(spanish);
        english.addActionListener(event -> chain.setLocale(Locale.ENGLISH));
        spanish.addActionListener(event -> chain.setLocale(SPANISH));
        language.add(english);
        language.add(spanish);
        add(language);
        retranslate();
    }

    /** Applies the texts of the language in use. */
    public void retranslate() {
        setText(Messages.text("menu.view"));
        language.setText(Messages.text("menu.view.language"));
        english.setText(Messages.text("language.english"));
        spanish.setText(Messages.text("language.spanish"));
        english.setSelected(Locale.ENGLISH.equals(Messages.locale()));
        spanish.setSelected(SPANISH.equals(Messages.locale()));
    }
}
