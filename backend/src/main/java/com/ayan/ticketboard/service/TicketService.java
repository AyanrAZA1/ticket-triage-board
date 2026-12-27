package com.ayan.ticketboard.service;

import com.ayan.ticketboard.dto.AddCommentRequest;
import com.ayan.ticketboard.dto.CommentResponse;
import com.ayan.ticketboard.dto.CreateTicketRequest;
import com.ayan.ticketboard.dto.PageResponse;
import com.ayan.ticketboard.dto.TicketDetail;
import com.ayan.ticketboard.dto.TicketSummary;
import com.ayan.ticketboard.dto.UpdateTicketRequest;
import com.ayan.ticketboard.model.Comment;
import com.ayan.ticketboard.model.Priority;
import com.ayan.ticketboard.model.StatusChange;
import com.ayan.ticketboard.model.Ticket;
import com.ayan.ticketboard.model.TicketStatus;
import com.ayan.ticketboard.repository.CommentRepository;
import com.ayan.ticketboard.repository.StatusChangeRepository;
import com.ayan.ticketboard.repository.TicketRepository;
import com.ayan.ticketboard.repository.TicketSpecifications;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TicketService {

    static final String DEFAULT_ACTOR = "Support agent";

    // The id decides the order when two tickets were created at the same moment.
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt", "id");

    private final TicketRepository ticketRepository;
    private final CommentRepository commentRepository;
    private final StatusChangeRepository statusChangeRepository;
    private final CsvExporter csvExporter;

    public TicketService(TicketRepository ticketRepository, CommentRepository commentRepository,
            StatusChangeRepository statusChangeRepository, CsvExporter csvExporter) {
        this.ticketRepository = ticketRepository;
        this.commentRepository = commentRepository;
        this.statusChangeRepository = statusChangeRepository;
        this.csvExporter = csvExporter;
    }

    public PageResponse<TicketSummary> listTickets(TicketStatus status, Priority priority, String search,
            int page, int size) {
        Specification<Ticket> filter = TicketSpecifications.matching(status, priority, cleanOrNull(search));
        Pageable pageable = PageRequest.of(page, size, NEWEST_FIRST);

        // JPA counts skipped rows with an int, so a page this far away cannot be queried. It is empty anyway.
        if (pageable.getOffset() > Integer.MAX_VALUE) {
            return PageResponse.from(new PageImpl<>(List.of(), pageable, ticketRepository.count(filter)));
        }
        return PageResponse.from(ticketRepository.findAll(filter, pageable).map(TicketSummary::from));
    }

    public String exportTickets(TicketStatus status, Priority priority, String search) {
        Specification<Ticket> filter = TicketSpecifications.matching(status, priority, cleanOrNull(search));
        return csvExporter.export(ticketRepository.findAll(filter, NEWEST_FIRST));
    }

    public TicketDetail getTicket(Long id) {
        return toDetail(findTicket(id));
    }

    @Transactional
    public TicketDetail createTicket(CreateTicketRequest request) {
        Priority priority = request.priority() == null ? Priority.MEDIUM : request.priority();
        Ticket ticket = new Ticket(
                clean(request.title()),
                clean(request.description()),
                priority,
                cleanOrNull(request.assignee()),
                now());
        return toDetail(ticketRepository.save(ticket));
    }

    /** The changed ticket needs no save() call: JPA writes it when the transaction ends. */
    @Transactional
    public TicketDetail updateTicket(Long id, UpdateTicketRequest request) {
        if (request.status() == null && request.priority() == null && request.assignee() == null) {
            throw new EmptyUpdateException();
        }

        Ticket ticket = findTicket(id);
        Instant now = now();
        boolean changed = false;

        if (request.status() != null && request.status() != ticket.getStatus()) {
            changeStatus(ticket, request.status(), request.actor(), now);
            changed = true;
        }
        if (request.priority() != null && request.priority() != ticket.getPriority()) {
            ticket.setPriority(request.priority());
            changed = true;
        }
        if (request.assignee() != null) {
            String newAssignee = cleanOrNull(request.assignee());
            if (!Objects.equals(newAssignee, ticket.getAssignee())) {
                ticket.setAssignee(newAssignee);
                changed = true;
            }
        }
        if (changed) {
            ticket.setUpdatedAt(now);
        }
        return toDetail(ticket);
    }

    @Transactional
    public CommentResponse addComment(Long ticketId, AddCommentRequest request) {
        Ticket ticket = findTicket(ticketId);
        Instant now = now();
        Comment comment = new Comment(ticket, clean(request.author()), clean(request.body()), now);
        ticket.setUpdatedAt(now);
        return CommentResponse.from(commentRepository.save(comment));
    }

    private void changeStatus(Ticket ticket, TicketStatus newStatus, String requestedActor, Instant now) {
        String actor = cleanOrNull(requestedActor);
        if (actor == null) {
            actor = DEFAULT_ACTOR;
        }
        statusChangeRepository.save(new StatusChange(ticket, ticket.getStatus(), newStatus, actor, now));
        ticket.setStatus(newStatus);
    }

    private Ticket findTicket(Long id) {
        return ticketRepository.findById(id).orElseThrow(() -> new TicketNotFoundException(id));
    }

    private TicketDetail toDetail(Ticket ticket) {
        List<StatusChange> history =
                statusChangeRepository.findByTicketIdOrderByChangedAtAscIdAsc(ticket.getId());
        return TicketDetail.from(ticket, history);
    }

    /** Milliseconds are enough here, and every database can store them without rounding. */
    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }

    /** Trims the text and removes the zero character, which PostgreSQL cannot store. */
    private static String clean(String text) {
        return text.replace("\u0000", "").trim();
    }

    private static String cleanOrNull(String text) {
        if (text == null) {
            return null;
        }
        String cleaned = clean(text);
        return cleaned.isEmpty() ? null : cleaned;
    }
}
