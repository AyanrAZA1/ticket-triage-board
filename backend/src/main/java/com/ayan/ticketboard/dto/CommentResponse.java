package com.ayan.ticketboard.dto;

import com.ayan.ticketboard.model.Comment;
import java.time.Instant;

public record CommentResponse(Long id, String author, String body, Instant createdAt) {

    public static CommentResponse from(Comment comment) {
        return new CommentResponse(
                comment.getId(), comment.getAuthor(), comment.getBody(), comment.getCreatedAt());
    }
}
