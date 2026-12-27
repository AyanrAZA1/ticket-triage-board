package com.ayan.ticketboard.dto;

import com.ayan.ticketboard.model.StatusChange;
import com.ayan.ticketboard.model.TicketStatus;
import java.time.Instant;

public record StatusChangeResponse(
        Long id,
        TicketStatus oldStatus,
        TicketStatus newStatus,
        String actor,
        Instant changedAt) {

    public static StatusChangeResponse from(StatusChange change) {
        return new StatusChangeResponse(
                change.getId(),
                change.getOldStatus(),
                change.getNewStatus(),
                change.getActor(),
                change.getChangedAt());
    }
}
