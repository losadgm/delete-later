package ips103.app.domain.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

import ips103.app.domain.validation.ValidationResult;
import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.value.TicketType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

/**
 * Entity in the domain that represents a ticket for a facility
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Ticket {
    /** Maximum length required by the description field. */
    public static final int MAX_DESCRIPTION_LENGTH = 500;

    private long id;
    private int version;
    private long facilityId;
    @NonNull
    private TicketType type;
    @NonNull
    private String description;
    @NonNull
    private TicketStatus status;
    private long authorId;
    /** Employee responsible; {@code null} while it is OPEN. */
    private Long assigneeId;
    private LocalDate openedOn;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * Validation fo the ticket fields
     *
     * @return the rules that were not fullfiled, empty if the ticket is valid.
     */
    public ValidationResult validate() {
        ValidationResult result = ValidationResult.valid();
        if (facilityId <= 0)
            result.add("facilityId", "ticket.facilityId.required");
        if (type == null)
            result.add("type", "ticket.type.required");
        if (description == null || description.isBlank())
            result.add("description", "ticket.description.required");
        else if (description.length() > MAX_DESCRIPTION_LENGTH)
            result.add("description", "ticket.description.tooLong");
        return result;
    }
}