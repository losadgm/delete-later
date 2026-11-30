package ips103.app.presentation.swing.personaldata;

import ips103.app.AppProperties;

/**
 * Who answers for the personal data the club keeps, as the privacy notice names it.
 *
 * @param controller name of the data controller.
 * @param contact    where a person writes about their data.
 */
public record PrivacyContact(String controller, String contact) {

    /** Checks that both are given. */
    public PrivacyContact {
        assert controller != null && !controller.isBlank() : "the data controller cannot be blank";
        assert contact != null && !contact.isBlank() : "the contact cannot be blank";
    }

    /**
     * Reads the controller and the contact from the configuration.
     *
     * @return the configured contact.
     * @throws IllegalStateException if the configuration does not name them.
     */
    public static PrivacyContact configured() {
        return new PrivacyContact(AppProperties.get("privacy.controller").trim(),
                AppProperties.get("privacy.contact").trim());
    }
}
