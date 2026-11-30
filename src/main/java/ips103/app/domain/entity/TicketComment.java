package ips103.app.domain.entity;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import ips103.app.domain.value.TicketCommentType;

/** An entry in the comment section */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TicketComment {
    private long id;
    private long ticketId;
    private long authorId;
    @NonNull
    private TicketCommentType kind;
    @NonNull
    private String text;
    private LocalDateTime createdAt;
}