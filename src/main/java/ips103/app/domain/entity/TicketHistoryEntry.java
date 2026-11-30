package ips103.app.domain.entity;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** An entry for the ticket. Who modified it and when */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TicketHistoryEntry {
    private long id;
    private long ticketId;
    /** Employee that made the change; {@code null} means that the change was made by the system. */
    private Long changedById;
    private String field;
    private String oldValue;
    private String newValue;
    private LocalDateTime changedAt;
}
