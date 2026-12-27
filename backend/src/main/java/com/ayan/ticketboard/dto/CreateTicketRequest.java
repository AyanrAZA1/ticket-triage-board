package com.ayan.ticketboard.dto;

import com.ayan.ticketboard.model.Priority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateTicketRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 120, message = "Title must be at most 120 characters")
        @Pattern(regexp = TextRules.NO_ZERO_CHARACTER, message = "Title contains a character that is not allowed")
        String title,

        @NotBlank(message = "Description is required")
        @Size(max = 4000, message = "Description must be at most 4000 characters")
        @Pattern(regexp = TextRules.NO_ZERO_CHARACTER, message = "Description contains a character that is not allowed")
        String description,

        Priority priority,

        @Size(max = 80, message = "Assignee must be at most 80 characters")
        @Pattern(regexp = TextRules.NO_ZERO_CHARACTER, message = "Assignee contains a character that is not allowed")
        String assignee) {
}
