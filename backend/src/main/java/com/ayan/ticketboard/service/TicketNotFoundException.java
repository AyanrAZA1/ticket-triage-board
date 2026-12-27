package com.ayan.ticketboard.service;

public class TicketNotFoundException extends RuntimeException {

    public TicketNotFoundException(Long id) {
        super("Ticket " + id + " was not found");
    }
}
