package com.ayan.ticketboard.dto;

import com.ayan.ticketboard.model.Priority;
import com.ayan.ticketboard.model.TicketStatus;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** A null field means "leave it unchanged". An empty assignee means "remove the assignee". */
public record UpdateTicketRequest(
        TicketStatus status,

        Priority priority,

        @Size(max = 80, message = "Assignee must be at most 80 characters")
        @Pattern(regexp = TextRules.NO_ZERO_CHARACTER, message = "Assignee contains a character that is not allowed")
        String assignee,

        @Size(max = 80, message = "Actor must be at most 80 characters")
        @Pattern(regexp = TextRules.NO_ZERO_CHARACTER, message = "Actor contains a character that is not allowed")
        String actor) {
}
