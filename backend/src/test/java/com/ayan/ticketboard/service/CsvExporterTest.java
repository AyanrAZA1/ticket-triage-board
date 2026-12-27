package com.ayan.ticketboard.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ayan.ticketboard.model.Priority;
import com.ayan.ticketboard.model.Ticket;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CsvExporterTest {

    private static final String HEADER =
            "ID,Title,Description,Status,Priority,Assignee,Created At,Updated At\r\n";

    private final CsvExporter exporter = new CsvExporter();

    @Test
    void noTicketsGivesOnlyTheHeaderRow() {
        assertThat(exporter.export(List.of())).isEqualTo(HEADER);
    }

    @Test
    void plainTicketIsWrittenWithoutQuotes() {
        String csv = exporter.export(List.of(ticket("Title", "Text", "Meera")));

        // The id is empty because this ticket was never saved.
        assertThat(csv).isEqualTo(HEADER
                + ",Title,Text,OPEN,LOW,Meera,2026-01-02T03:04:05Z,2026-01-02T03:04:05Z\r\n");
    }

    @Test
    void missingAssigneeIsAnEmptyCell() {
        assertThat(exporter.export(List.of(ticket("Title", "Text", null)))).contains(",OPEN,LOW,,2026-");
    }

    @Test
    void commaQuoteAndLineBreakAreQuoted() {
        String csv = exporter.export(List.of(ticket("One, two", "He said \"hi\"\nthen left", null)));

        assertThat(csv).contains(",\"One, two\",\"He said \"\"hi\"\"\nthen left\",");
    }

    @ParameterizedTest
    @ValueSource(strings = {"=1+1", "+1", "-1", "@SUM(A1)", "\tx"})
    void cellThatLooksLikeAFormulaGetsALeadingApostrophe(String title) {
        assertThat(exporter.export(List.of(ticket(title, "Text", null)))).contains(",'" + title + ",Text,");
    }

    @Test
    void cellStartingWithCarriageReturnGetsApostropheAndQuotes() {
        assertThat(exporter.export(List.of(ticket("\rx", "Text", null)))).contains(",\"'\rx\",Text,");
    }

    @Test
    void formulaCheckAlsoCoversDescriptionAndAssignee() {
        assertThat(exporter.export(List.of(ticket("Title", "=A1", "@Meera")))).contains(",'=A1,OPEN,LOW,'@Meera,");
    }

    @Test
    void formulaSignInTheMiddleOfTheTextIsLeftAlone() {
        assertThat(exporter.export(List.of(ticket("a=b", "x-y", null)))).contains(",a=b,x-y,");
    }

    private Ticket ticket(String title, String description, String assignee) {
        return new Ticket(title, description, Priority.LOW, assignee, Instant.parse("2026-01-02T03:04:05Z"));
    }
}
