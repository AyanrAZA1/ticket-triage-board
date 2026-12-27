package com.ayan.ticketboard.controller;

import com.ayan.ticketboard.dto.AddCommentRequest;
import com.ayan.ticketboard.dto.CommentResponse;
import com.ayan.ticketboard.dto.CreateTicketRequest;
import com.ayan.ticketboard.dto.PageResponse;
import com.ayan.ticketboard.dto.TextRules;
import com.ayan.ticketboard.dto.TicketDetail;
import com.ayan.ticketboard.dto.TicketSummary;
import com.ayan.ticketboard.dto.UpdateTicketRequest;
import com.ayan.ticketboard.model.Priority;
import com.ayan.ticketboard.model.TicketStatus;
import com.ayan.ticketboard.service.TicketService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    // Tells Excel that the file is UTF-8. Without it, accents and Hindi text look broken there.
    private static final String UTF8_MARK = "\uFEFF";

    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @GetMapping
    public PageResponse<TicketSummary> listTickets(
            @RequestParam(required = false) TicketStatus status,
            @RequestParam(required = false) Priority priority,
            @RequestParam(required = false)
            @Pattern(regexp = TextRules.NO_ZERO_CHARACTER, message = "search contains a character that is not allowed")
            String search,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "page must be 0 or more") int page,
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "size must be between 1 and 100")
            @Max(value = 100, message = "size must be between 1 and 100") int size) {
        return ticketService.listTickets(status, priority, search, page, size);
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportTickets(
            @RequestParam(required = false) TicketStatus status,
            @RequestParam(required = false) Priority priority,
            @RequestParam(required = false)
            @Pattern(regexp = TextRules.NO_ZERO_CHARACTER, message = "search contains a character that is not allowed")
            String search) {
        String csv = ticketService.exportTickets(status, priority, search);
        return ResponseEntity.ok()
                .contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"tickets.csv\"")
                .body((UTF8_MARK + csv).getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/{id}")
    public TicketDetail getTicket(@PathVariable Long id) {
        return ticketService.getTicket(id);
    }

    @PostMapping
    public ResponseEntity<TicketDetail> createTicket(@Valid @RequestBody CreateTicketRequest request) {
        TicketDetail ticket = ticketService.createTicket(request);
        return ResponseEntity.created(URI.create("/api/tickets/" + ticket.id())).body(ticket);
    }

    @PatchMapping("/{id}")
    public TicketDetail updateTicket(@PathVariable Long id, @Valid @RequestBody UpdateTicketRequest request) {
        return ticketService.updateTicket(id, request);
    }

    @PostMapping("/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponse addComment(@PathVariable Long id, @Valid @RequestBody AddCommentRequest request) {
        return ticketService.addComment(id, request);
    }
}
