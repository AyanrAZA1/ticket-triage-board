package com.ayan.ticketboard.dto;

import com.ayan.ticketboard.model.Priority;
import com.ayan.ticketboard.model.Ticket;
import com.ayan.ticketboard.model.TicketStatus;
import java.time.Instant;

/** One row of the ticket list. */
public record TicketSummary(
        Long id,
        String title,
        TicketStatus status,
        Priority priority,
        String assignee,
        Instant createdAt,
        Instant updatedAt) {

    public static TicketSummary from(Ticket ticket) {
        return new TicketSummary(
                ticket.getId(),
                ticket.getTitle(),
                ticket.getStatus(),
                ticket.getPriority(),
                ticket.getAssignee(),
                ticket.getCreatedAt(),
                ticket.getUpdatedAt());
    }
}
