package com.ayan.ticketboard.config;

import com.ayan.ticketboard.model.Comment;
import com.ayan.ticketboard.model.Priority;
import com.ayan.ticketboard.model.StatusChange;
import com.ayan.ticketboard.model.Ticket;
import com.ayan.ticketboard.model.TicketStatus;
import com.ayan.ticketboard.repository.CommentRepository;
import com.ayan.ticketboard.repository.StatusChangeRepository;
import com.ayan.ticketboard.repository.TicketRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adds made-up sample tickets on the first start, so the board is not empty.
 * Spring calls it when all beans are ready but before the web server accepts requests, so nobody
 * can see the board half filled.
 */
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DataSeeder implements SmartInitializingSingleton {

    private final TicketRepository ticketRepository;
    private final CommentRepository commentRepository;
    private final StatusChangeRepository statusChangeRepository;

    public DataSeeder(TicketRepository ticketRepository, CommentRepository commentRepository,
            StatusChangeRepository statusChangeRepository) {
        this.ticketRepository = ticketRepository;
        this.commentRepository = commentRepository;
        this.statusChangeRepository = statusChangeRepository;
    }

    @Override
    @Transactional
    public void afterSingletonsInstantiated() {
        if (ticketRepository.count() > 0) {
            return;
        }

        Ticket invoice = addTicket(240, Priority.LOW, "Ravi", "Invoice shows the old address",
                "We moved office last month, but new invoices still print the old address.");
        addComment(invoice, 236, "Ravi", "Address updated in the billing profile.");
        changeStatus(invoice, 235, TicketStatus.RESOLVED, "Ravi");
        changeStatus(invoice, 190, TicketStatus.CLOSED, "Meera");

        Ticket duplicateCharge = addTicket(216, Priority.URGENT, "Meera", "Charged twice for one order",
                "The same order appears two times on the card statement.");
        changeStatus(duplicateCharge, 215, TicketStatus.IN_PROGRESS, "Meera");
        addComment(duplicateCharge, 214, "Meera", "Confirmed the double charge. Refund requested.");
        addComment(duplicateCharge, 192, "Tomas", "Refund has been sent.");
        changeStatus(duplicateCharge, 191, TicketStatus.RESOLVED, "Tomas");
        changeStatus(duplicateCharge, 168, TicketStatus.CLOSED, "Meera");

        Ticket slowReports = addTicket(170, Priority.MEDIUM, "Tomas", "Monthly report takes minutes to open",
                "Opening the monthly report takes about three minutes. Other pages are fast.");
        changeStatus(slowReports, 165, TicketStatus.IN_PROGRESS, "Tomas");
        addComment(slowReports, 160, "Tomas", "The report loads every row at once. Working on paging.");
        changeStatus(slowReports, 120, TicketStatus.RESOLVED, "Tomas");

        addTicket(150, Priority.LOW, null, "Please add a dark theme",
                "Our team works late shifts and would like a dark theme.");

        Ticket resetEmail = addTicket(122, Priority.HIGH, "Meera", "Password reset email never arrives",
                "I asked for a reset link three times. Nothing in the inbox or the spam folder.");
        changeStatus(resetEmail, 121, TicketStatus.IN_PROGRESS, "Meera");
        addComment(resetEmail, 120, "Meera", "Checking the mail logs.");
        addComment(resetEmail, 98, "Ravi", "The mail queue was stuck. Watching it after a restart.");

        Ticket export = addTicket(96, Priority.MEDIUM, "Ravi", "Exported file has broken accents",
                "Names with accents look wrong after opening the exported file.");
        addComment(export, 90, "Ravi", "Which program do you use to open the file?");
        changeStatus(export, 72, TicketStatus.RESOLVED, "Ravi");

        Ticket login = addTicket(74, Priority.URGENT, "Tomas", "Nobody in our team can log in",
                "Since this morning everyone gets the message \"Session expired\" right after login.");
        changeStatus(login, 73, TicketStatus.IN_PROGRESS, "Tomas");
        addComment(login, 73, "Tomas", "I can reproduce it. Looking at the session settings.");

        addTicket(52, Priority.MEDIUM, null, "How do I change my display name?",
                "I cannot find where to change the name shown next to my comments.");

        Ticket upload = addTicket(45, Priority.HIGH, "Asha", "Large attachments fail to upload",
                "Files above 10 MB stop at 99% and then show an error.");
        addComment(upload, 40, "Asha", "Small files work. Testing with different sizes.");

        Ticket notifications = addTicket(28, Priority.LOW, "Asha", "Too many notification emails",
                "I get one email for every comment. A daily summary would be better.");
        changeStatus(notifications, 26, TicketStatus.IN_PROGRESS, "Asha");

        addTicket(9, Priority.HIGH, null, "Search does not find older tickets",
                "Searching for a ticket from last year returns an empty list.");

        Ticket checkout = addTicket(2, Priority.URGENT, null, "Checkout page is blank",
                "The checkout page stays white after pressing Pay. Tried two browsers.");
        addComment(checkout, 1, "Asha", "Two more customers reported the same problem.");
    }

    private Ticket addTicket(int hoursAgo, Priority priority, String assignee, String title,
            String description) {
        return ticketRepository.save(new Ticket(title, description, priority, assignee, timeAgo(hoursAgo)));
    }

    private void addComment(Ticket ticket, int hoursAgo, String author, String body) {
        Instant time = timeAgo(hoursAgo);
        commentRepository.save(new Comment(ticket, author, body, time));
        ticket.setUpdatedAt(time);
    }

    private void changeStatus(Ticket ticket, int hoursAgo, TicketStatus newStatus, String actor) {
        Instant time = timeAgo(hoursAgo);
        statusChangeRepository.save(new StatusChange(ticket, ticket.getStatus(), newStatus, actor, time));
        ticket.setStatus(newStatus);
        ticket.setUpdatedAt(time);
    }

    private Instant timeAgo(int hours) {
        return Instant.now().minus(Duration.ofHours(hours)).truncatedTo(ChronoUnit.MILLIS);
    }
}
