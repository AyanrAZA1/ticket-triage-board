package com.ayan.ticketboard.dto;

import com.ayan.ticketboard.model.Priority;
import com.ayan.ticketboard.model.StatusChange;
import com.ayan.ticketboard.model.Ticket;
import com.ayan.ticketboard.model.TicketStatus;
import java.time.Instant;
import java.util.List;

/** One ticket with its comments and status history, both oldest first. */
public record TicketDetail(
        Long id,
        String title,
        String description,
        TicketStatus status,
        Priority priority,
        String assignee,
        Instant createdAt,
        Instant updatedAt,
        List<CommentResponse> comments,
        List<StatusChangeResponse> statusHistory) {

    public static TicketDetail from(Ticket ticket, List<StatusChange> statusChanges) {
        return new TicketDetail(
                ticket.getId(),
                ticket.getTitle(),
                ticket.getDescription(),
                ticket.getStatus(),
                ticket.getPriority(),
                ticket.getAssignee(),
                ticket.getCreatedAt(),
                ticket.getUpdatedAt(),
                ticket.getComments().stream().map(CommentResponse::from).toList(),
                statusChanges.stream().map(StatusChangeResponse::from).toList());
    }
}
