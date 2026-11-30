package ips103.app.presentation.swing.personaldata;

import java.awt.Color;
import java.util.Optional;

import javax.swing.JLabel;
import javax.swing.JPanel;

import ips103.app.domain.entity.Person;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.personaldata.PersonalDataService.Employment;
import ips103.app.service.personaldata.PersonalDataService.Membership;
import ips103.app.service.personaldata.PersonalDataService.PersonalData;
import net.miginfocom.swing.MigLayout;

/**
 * Who a person is to the club: their personal data, their account and their roles,
 * one line each with its name on the left.
 */
final class ProfileGrid {
    private static final Color MUTED = new Color(0x6B6B66);

    private ProfileGrid() {
    }

    /**
     * Lays out the profile of a person.
     *
     * @param data the data of the person.
     * @return the grid, the roles they do not hold left out.
     */
    static JPanel of(PersonalData data) {
        JPanel grid = new JPanel(new MigLayout("wrap 2, insets 0, gapy 6", "[160!]12[grow,fill]", ""));
        grid.setOpaque(false);
        Person person = data.person();
        line(grid, "personaldata.nif", person.getNif());
        line(grid, "personaldata.name", person.getName());
        line(grid, "personaldata.surname", person.getSurname());
        line(grid, "personaldata.email", person.getEmail());
        line(grid, "personaldata.address", PersonalDataTexts.address(person));
        line(grid, "personaldata.account", data.account()
                .map(account -> Messages.format("personaldata.account.value", account.username(),
                        Messages.text("role." + account.role().name())))
                .orElse(Messages.text("personaldata.none")));
        data.membership().ifPresent(membership -> membership(grid, membership));
        data.employment().ifPresent(employment -> employment(grid, employment));
        return grid;
    }

    private static void membership(JPanel grid, Membership membership) {
        line(grid, "personaldata.membership", Messages.format("personaldata.numbered", Messages.text(
                membership.active() ? "personaldata.membership.active" : "personaldata.membership.ended"),
                String.valueOf(membership.number())));
        line(grid, "personaldata.category", Messages.text("personaldata.category." + membership.category().name()));
        line(grid, "personaldata.family", Messages.text(membership.familyEligible() ? "personaldata.family.yes"
                : "personaldata.family.no"));
    }

    private static void employment(JPanel grid, Employment employment) {
        line(grid, "personaldata.employment", Messages.format("personaldata.numbered", Messages.text(
                employment.active() ? "personaldata.employment.active" : "personaldata.employment.ended"),
                String.valueOf(employment.number())));
        line(grid, "personaldata.team", team(employment.workTeam()));
        line(grid, "personaldata.schedule", employment.schedule().isEmpty() ? Messages.text("personaldata.none")
                : PersonalDataTexts.schedule(employment.schedule()));
    }

    private static String team(Optional<String> name) {
        return name.orElse(Messages.text("personaldata.none"));
    }

    private static void line(JPanel grid, String nameKey, String value) {
        JLabel name = new JLabel(Messages.text(nameKey));
        name.setForeground(MUTED);
        grid.add(name, "aligny top");
        grid.add(Cards.wrapped(value), "growx, wmin 0");
    }
}
