package com.ayan.ticketboard.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddCommentRequest(
        @NotBlank(message = "Author is required")
        @Size(max = 80, message = "Author must be at most 80 characters")
        @Pattern(regexp = TextRules.NO_ZERO_CHARACTER, message = "Author contains a character that is not allowed")
        String author,

        @NotBlank(message = "Comment is required")
        @Size(max = 2000, message = "Comment must be at most 2000 characters")
        @Pattern(regexp = TextRules.NO_ZERO_CHARACTER, message = "Comment contains a character that is not allowed")
        String body) {
}
