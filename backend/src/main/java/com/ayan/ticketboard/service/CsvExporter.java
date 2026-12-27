package com.ayan.ticketboard.service;

import com.ayan.ticketboard.model.Ticket;
import java.util.List;
import org.springframework.stereotype.Component;

/** Turns tickets into CSV text, following the quoting rules of RFC 4180. */
@Component
public class CsvExporter {

    private static final String HEADER =
            "ID,Title,Description,Status,Priority,Assignee,Created At,Updated At";
    private static final String LINE_END = "\r\n";
    private static final String FORMULA_STARTS = "=+-@\t\r";

    public String export(List<Ticket> tickets) {
        StringBuilder csv = new StringBuilder(HEADER).append(LINE_END);
        for (Ticket ticket : tickets) {
            csv.append(toRow(ticket)).append(LINE_END);
        }
        return csv.toString();
    }

    private String toRow(Ticket ticket) {
        return String.join(",",
                toCell(ticket.getId()),
                toCell(ticket.getTitle()),
                toCell(ticket.getDescription()),
                toCell(ticket.getStatus()),
                toCell(ticket.getPriority()),
                toCell(ticket.getAssignee()),
                toCell(ticket.getCreatedAt()),
                toCell(ticket.getUpdatedAt()));
    }

    private String toCell(Object value) {
        if (value == null) {
            return "";
        }
        return quoteIfNeeded(blockFormula(value.toString()));
    }

    /** A spreadsheet runs a cell like "=1+1" as a formula. A leading ' makes it plain text. */
    private String blockFormula(String text) {
        if (!text.isEmpty() && FORMULA_STARTS.indexOf(text.charAt(0)) >= 0) {
            return "'" + text;
        }
        return text;
    }

    private String quoteIfNeeded(String text) {
        boolean needsQuotes = text.contains(",") || text.contains("\"")
                || text.contains("\n") || text.contains("\r");
        if (!needsQuotes) {
            return text;
        }
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}
