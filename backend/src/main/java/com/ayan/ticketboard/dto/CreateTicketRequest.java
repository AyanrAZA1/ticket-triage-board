package com.ayan.ticketboard.dto;

import com.ayan.ticketboard.model.Priority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateTicketRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 120, message = "Title must be at most 120 characters")
        String title,

        @NotBlank(message = "Description is required")
        @Size(max = 4000, message = "Description must be at most 4000 characters")
        String description,

        Priority priority,

        @Size(max = 80, message = "Assignee must be at most 80 characters")
        String assignee) {
}
