package ips103.app.presentation.swing.dashboard;

import java.time.LocalDate;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.value.TicketType;
import ips103.app.presentation.swing.facilitymap.TicketInvolvement;

/**
 * A ticket waiting to be resolved, as the dashboard lists it.
 *
 * @param ticketId    id of the ticket.
 * @param facility    name of its facility, in the language in use.
 * @param type        what it is about.
 * @param status      how far it got.
 * @param openedOn    day it was opened.
 * @param involvement the part the person signed in takes in it, empty when none.
 */
record PendingTicket(long ticketId, String facility, TicketType type, TicketStatus status, LocalDate openedOn,
        Set<TicketInvolvement> involvement) {

    /** Keeps a copy of the involvement, in its order. */
    PendingTicket {
        Set<TicketInvolvement> parts = EnumSet.noneOf(TicketInvolvement.class);
        parts.addAll(involvement);
        involvement = Collections.unmodifiableSet(parts);
    }

    /** @return whether the person takes part in it, and may open it. */
    boolean opens() {
        return !involvement.isEmpty();
    }
}
