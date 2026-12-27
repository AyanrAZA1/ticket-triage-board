package com.ayan.ticketboard.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ayan.ticketboard.model.Priority;
import com.ayan.ticketboard.model.Ticket;
import com.ayan.ticketboard.model.TicketStatus;
import com.ayan.ticketboard.repository.CommentRepository;
import com.ayan.ticketboard.repository.StatusChangeRepository;
import com.ayan.ticketboard.repository.TicketRepository;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Create, change and comment through the API, each request in its own transaction like in real use.
 * That is why this class cleans up by hand instead of using @Transactional.
 */
@SpringBootTest
@AutoConfigureMockMvc
class TicketLifecycleIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private TicketRepository ticketRepository;
    @Autowired
    private CommentRepository commentRepository;
    @Autowired
    private StatusChangeRepository statusChangeRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PlatformTransactionManager transactionManager;

    @AfterEach
    void cleanUp() {
        commentRepository.deleteAll();
        statusChangeRepository.deleteAll();
        ticketRepository.deleteAll();
    }

    @Test
    void createdTicketCanBeReadBack() throws Exception {
        String url = createTicket();

        mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Printer broken"))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.comments", hasSize(0)))
                .andExpect(jsonPath("$.statusHistory", hasSize(0)));
    }

    @Test
    void statusChangesAreKeptOldestFirstAndRepeatedStatusAddsNothing() throws Exception {
        String url = createTicket();

        send(patch(url), "{\"status\":\"IN_PROGRESS\",\"actor\":\"Asha\"}").andExpect(status().isOk());
        send(patch(url), "{\"status\":\"IN_PROGRESS\"}").andExpect(status().isOk());
        send(patch(url), "{\"status\":\"RESOLVED\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.statusHistory[*].oldStatus", contains("OPEN", "IN_PROGRESS")))
                .andExpect(jsonPath("$.statusHistory[*].newStatus", contains("IN_PROGRESS", "RESOLVED")))
                .andExpect(jsonPath("$.statusHistory[*].actor", contains("Asha", "Support agent")));

        mockMvc.perform(get(url)).andExpect(jsonPath("$.statusHistory", hasSize(2)));
    }

    @Test
    void patchChangesOnlyTheGivenFields() throws Exception {
        String url = createTicket();

        send(patch(url), "{\"priority\":\"URGENT\",\"assignee\":null}").andExpect(status().isOk());

        mockMvc.perform(get(url))
                .andExpect(jsonPath("$.priority").value("URGENT"))
                .andExpect(jsonPath("$.assignee").value("Meera"))
                .andExpect(jsonPath("$.status").value("OPEN"));

        send(patch(url), "{\"assignee\":\"\"}").andExpect(status().isOk());

        mockMvc.perform(get(url)).andExpect(jsonPath("$.assignee").isEmpty());
    }

    @Test
    void changesToDifferentFieldsAtTheSameMomentAreBothKept() throws Exception {
        String url = createTicket();
        Long id = Long.valueOf(url.substring(url.lastIndexOf('/') + 1));
        TransactionTemplate first = new TransactionTemplate(transactionManager);
        TransactionTemplate second = new TransactionTemplate(transactionManager);
        second.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        first.executeWithoutResult(outer -> {
            Ticket ticket = ticketRepository.findById(id).orElseThrow();
            // While the first change is open, someone else changes the priority and is finished first.
            second.executeWithoutResult(inner ->
                    ticketRepository.findById(id).orElseThrow().setPriority(Priority.URGENT));
            ticket.setStatus(TicketStatus.CLOSED);
        });

        mockMvc.perform(get(url))
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.priority").value("URGENT"));
    }

    @Test
    void commentsAreKeptOldestFirst() throws Exception {
        String url = createTicket();

        send(post(url + "/comments"), "{\"author\":\"Asha\",\"body\":\"First\"}").andExpect(status().isCreated());
        send(post(url + "/comments"), "{\"author\":\"Ravi\",\"body\":\"Second\"}").andExpect(status().isCreated());

        mockMvc.perform(get(url)).andExpect(jsonPath("$.comments[*].body", contains("First", "Second")));
    }

    @Test
    void zeroCharacterIsRefusedInTextAndSearch() throws Exception {
        send(post("/api/tickets"), "{\"title\":\"\\u0000\",\"description\":\"Text\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("title"));
        mockMvc.perform(get("/api/tickets").param("search", "a\0b"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("search"));

        assertThat(ticketRepository.count()).isZero();
    }

    @Test
    void emptyPatchIsRejected() throws Exception {
        String url = createTicket();

        send(patch(url), "{\"actor\":\"Asha\"}").andExpect(status().isBadRequest());
    }

    @Test
    void commentOnAnUnknownTicketGives404AndSavesNothing() throws Exception {
        send(post("/api/tickets/999999/comments"), "{\"author\":\"Asha\",\"body\":\"Hello\"}")
                .andExpect(status().isNotFound());

        assertThat(commentRepository.count()).isZero();
    }

    @Test
    void statusAndPriorityAreStoredAsPlainText() {
        List<String> types = jdbcTemplate.queryForList("""
                SELECT data_type FROM information_schema.columns
                WHERE LOWER(table_name) IN ('tickets', 'status_changes')
                AND LOWER(column_name) IN ('status', 'priority', 'old_status', 'new_status')
                """, String.class);

        assertThat(types).hasSize(4).containsOnly("CHARACTER VARYING");
    }

    /** Creates a ticket and returns its URL. */
    private String createTicket() throws Exception {
        return send(post("/api/tickets"),
                "{\"title\":\"Printer broken\",\"description\":\"It smokes\",\"assignee\":\"Meera\"}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
