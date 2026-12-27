package com.ayan.ticketboard.service;

/** Thrown when an update request does not say what to change. */
public class EmptyUpdateException extends RuntimeException {

    public EmptyUpdateException() {
        super("Send at least one of: status, priority, assignee");
    }
}
