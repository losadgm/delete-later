package ips103.app.presentation.swing.ticket.form;

import ips103.app.domain.entity.Ticket;
import ips103.app.domain.value.TicketType;

/**
 * State of the new ticket window. It only keeps what the employee types or
 * chooses: the date, time and status are set by the service when it opens the
 * ticket.
 */
public class NewTicketViewModel {
    private long facilityId;
    private TicketType type;
    private String description = "";
    private long authorId;

    /** @return the facility chosen, 0 if none. */
    public long getFacilityId() {
        return facilityId;
    }

    /** @param facilityId facility chosen in the window, 0 if none. */
    public void setFacilityId(long facilityId) {
        this.facilityId = facilityId;
    }

    /** @return the type chosen, {@code null} if none. */
    public TicketType getType() {
        return type;
    }

    /** @param type type chosen in the window, {@code null} if none. */
    public void setType(TicketType type) {
        this.type = type;
    }

    /** @return the description written in the window. */
    public String getDescription() {
        return description;
    }

    /** @param description description written in the window. */
    public void setDescription(String description) {
        this.description = description;
    }

    /** @return the employee who opens the ticket, 0 if none. */
    public long getAuthorId() {
        return authorId;
    }

    /** @param authorId employee chosen in the window, 0 if none. */
    public void setAuthorId(long authorId) {
        this.authorId = authorId;
    }

    /**
     * Builds the ticket to send to the service. Missing data is left missing,
     * so the service reports it as a broken rule.
     *
     * @return the ticket with the four fields the employee fills in.
     */
    public Ticket toTicket() {
        Ticket ticket = new Ticket();
        ticket.setFacilityId(facilityId);
        if (type != null)
            ticket.setType(type);
        ticket.setDescription(description == null ? "" : description);
        ticket.setAuthorId(authorId);
        return ticket;
    }
}