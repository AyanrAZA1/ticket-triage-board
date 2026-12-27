package com.ayan.ticketboard.repository;

import com.ayan.ticketboard.model.Priority;
import com.ayan.ticketboard.model.Ticket;
import com.ayan.ticketboard.model.TicketStatus;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/** Builds the WHERE part of the ticket query. */
public final class TicketSpecifications {

    private static final char ESCAPE = '\\';

    private TicketSpecifications() {
    }

    /** Every filter that is not null is joined with AND. With no filter, all tickets match. */
    public static Specification<Ticket> matching(TicketStatus status, Priority priority, String search) {
        return (ticket, query, builder) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (status != null) {
                conditions.add(builder.equal(ticket.get("status"), status));
            }
            if (priority != null) {
                conditions.add(builder.equal(ticket.get("priority"), priority));
            }
            if (search != null) {
                String pattern = "%" + escapeWildcards(search.toLowerCase(Locale.ROOT)) + "%";
                conditions.add(builder.or(
                        builder.like(builder.lower(ticket.get("title")), pattern, ESCAPE),
                        builder.like(builder.lower(ticket.get("description")), pattern, ESCAPE)));
            }
            return builder.and(conditions.toArray(new Predicate[0]));
        };
    }

    /** In SQL LIKE, % and _ are wildcards. Escaping makes them match as plain characters. */
    private static String escapeWildcards(String text) {
        // The backslash goes first, otherwise it would escape the backslashes added for % and _.
        return text.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
