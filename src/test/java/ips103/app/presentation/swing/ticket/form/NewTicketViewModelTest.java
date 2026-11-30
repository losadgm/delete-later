package ips103.app.presentation.swing.ticket.form;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Unit tests of the form state of a new ticket, without any window.
 */
class NewTicketViewModelTest {

    @Test
    void aMissingDescriptionIsSentEmptyRatherThanNull() {
        NewTicketViewModel model = new NewTicketViewModel();
        model.setDescription(null);

        assertEquals("", model.toTicket().getDescription());
    }

}
