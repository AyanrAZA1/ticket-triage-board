package com.ayan.ticketboard.dto;

/** Rules shared by the text fields of all requests. */
public final class TextRules {

    /** PostgreSQL cannot store the character with code zero, so it is refused with a clear message. */
    public static final String NO_ZERO_CHARACTER = "[^\\x00]*";

    private TextRules() {
    }
}
