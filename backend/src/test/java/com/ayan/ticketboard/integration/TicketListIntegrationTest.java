package com.ayan.ticketboard.integration;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ayan.ticketboard.model.Priority;
import com.ayan.ticketboard.model.Ticket;
import com.ayan.ticketboard.model.TicketStatus;
import com.ayan.ticketboard.repository.TicketRepository;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.transaction.annotation.Transactional;

/** Filters, search, paging and export against a real (in-memory) database. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional // Each test is rolled back, so every test starts with an empty database.
class TicketListIntegrationTest {

    private static final Instant TIME = Instant.parse("2026-01-01T10:00:00Z");
    private static final String CSV_HEADER =
            "ID,Title,Description,Status,Priority,Assignee,Created At,Updated At\r\n";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private TicketRepository ticketRepository;

    private int minutes;

    @BeforeEach
    void setUp() {
        minutes = 0;
    }

    @Test
    void emptyDatabaseGives200WithAnEmptyPage() throws Exception {
        list("")
                .andExpect(content().json("""
                        {"content": [], "page": 0, "size": 10, "totalElements": 0, "totalPages": 0}
                        """));
    }

    @Test
    void statusFilterAlone() throws Exception {
        saveFilterExamples();

        list("?status=OPEN").andExpect(titles("printer open low", "login open high", "printer open high"));
    }

    @Test
    void priorityFilterAlone() throws Exception {
        saveFilterExamples();

        list("?priority=HIGH").andExpect(titles("printer closed high", "login open high", "printer open high"));
    }

    @Test
    void statusAndPriorityTogetherReturnOnlyTicketsMatchingBoth() throws Exception {
        saveFilterExamples();

        list("?status=OPEN&priority=HIGH")
                .andExpect(titles("login open high", "printer open high"))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void statusPriorityAndSearchTogetherReturnOnlyTicketsMatchingAllThree() throws Exception {
        saveFilterExamples();

        list("?status=OPEN&priority=HIGH&search=printer").andExpect(titles("printer open high"));
    }

    @Test
    void filtersThatMatchNothingTogetherGiveAnEmptyPage() throws Exception {
        saveFilterExamples();

        list("?status=CLOSED&priority=LOW")
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void searchLooksInTitleAndDescriptionInAnyLetterCase() throws Exception {
        save("Broken PRINTER", "x");
        save("Other", "The Printer is on fire");
        save("Nothing here", "x");

        list("?search=pRiNtEr").andExpect(titles("Other", "Broken PRINTER"));
    }

    @Test
    void wildcardCharactersInSearchArePlainCharacters() throws Exception {
        save("Stuck at 99%", "x");
        save("Stuck at 99 files", "x");
        save("file_name", "x");
        save("fileXname", "x");
        save("C:\\temp", "x");

        list("?search={text}", "99%").andExpect(titles("Stuck at 99%"));
        list("?search={text}", "%").andExpect(titles("Stuck at 99%"));
        list("?search={text}", "file_name").andExpect(titles("file_name"));
        list("?search={text}", "\\").andExpect(titles("C:\\temp"));
    }

    @Test
    void searchIsTrimmedAndBlankSearchMeansNoFilter() throws Exception {
        save("One", "x");
        save("Two", "x");

        list("?search={text}", "  one ").andExpect(titles("One"));
        list("?search={text}", "   ").andExpect(titles("Two", "One"));
    }

    @Test
    void veryLongSearchGivesAnEmptyPage() throws Exception {
        save("One", "x");

        list("?search=" + "a".repeat(5000)).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void newestTicketComesFirstEvenWhenSavedInAnotherOrder() throws Exception {
        saveAt("middle", TIME.plusSeconds(60));
        saveAt("newest", TIME.plusSeconds(120));
        saveAt("oldest", TIME);

        list("").andExpect(titles("newest", "middle", "oldest"));
    }

    @Test
    void ticketsCreatedAtTheSameMomentAreOrderedByIdDescending() throws Exception {
        saveAt("first", TIME);
        saveAt("second", TIME);
        saveAt("third", TIME);

        list("").andExpect(titles("third", "second", "first"));
    }

    @Test
    void pagesSplitTheListAndReportTheTotals() throws Exception {
        for (int number = 1; number <= 5; number++) {
            save("Ticket " + number, "x");
        }

        list("?size=2")
                .andExpect(titles("Ticket 5", "Ticket 4"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3));
        list("?size=2&page=2").andExpect(titles("Ticket 1"));
    }

    @Test
    void pageAfterTheLastOneIsEmptyButKeepsTheTotal() throws Exception {
        save("One", "x");

        list("?page=5").andExpect(jsonPath("$.content", hasSize(0))).andExpect(jsonPath("$.totalElements").value(1));
        list("?page=" + Integer.MAX_VALUE + "&size=100")
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void exportUsesAllFiltersAndIgnoresPaging() throws Exception {
        saveFilterExamples();
        Ticket match = save("=printer, \"big\"", "x", TicketStatus.CLOSED, Priority.LOW);

        mockMvc.perform(get("/api/tickets/export?status=CLOSED&priority=LOW&search=printer&size=0"))
                .andExpect(status().isOk())
                .andExpect(content().string("\uFEFF" + CSV_HEADER + match.getId()
                        + ",\"'=printer, \"\"big\"\"\",x,CLOSED,LOW,,2026-01-01T10:05:00Z,2026-01-01T10:05:00Z\r\n"));
    }

    @Test
    void exportOfAnEmptyDatabaseGivesOnlyTheHeader() throws Exception {
        mockMvc.perform(get("/api/tickets/export"))
                .andExpect(status().isOk())
                .andExpect(content().string("\uFEFF" + CSV_HEADER));
    }

    /** Some tickets match only one of the filters, so a filter that is silently ignored fails the tests. */
    private void saveFilterExamples() {
        save("printer open high", "x", TicketStatus.OPEN, Priority.HIGH);
        save("login open high", "x", TicketStatus.OPEN, Priority.HIGH);
        save("printer open low", "x", TicketStatus.OPEN, Priority.LOW);
        save("printer closed high", "x", TicketStatus.CLOSED, Priority.HIGH);
    }

    private void save(String title, String description) {
        save(title, description, TicketStatus.OPEN, Priority.MEDIUM);
    }

    /** Every saved ticket is one minute newer than the one before. */
    private Ticket save(String title, String description, TicketStatus status, Priority priority) {
        minutes++;
        Ticket ticket = new Ticket(title, description, priority, null, TIME.plusSeconds(60L * minutes));
        ticket.setStatus(status);
        return ticketRepository.save(ticket);
    }

    private void saveAt(String title, Instant createdAt) {
        ticketRepository.save(new Ticket(title, "x", Priority.MEDIUM, null, createdAt));
    }

    private ResultActions list(String query, Object... values) throws Exception {
        return mockMvc.perform(get("/api/tickets" + query, values)).andExpect(status().isOk());
    }

    private ResultMatcher titles(String... expected) {
        return jsonPath("$.content[*].title", contains(expected));
    }
}
