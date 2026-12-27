package com.ayan.ticketboard.repository;

import com.ayan.ticketboard.model.Comment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommentRepository extends JpaRepository<Comment, Long> {
}
