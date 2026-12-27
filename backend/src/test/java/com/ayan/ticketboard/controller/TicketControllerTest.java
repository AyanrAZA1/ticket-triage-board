package com.ayan.ticketboard.controller;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ayan.ticketboard.dto.AddCommentRequest;
import com.ayan.ticketboard.dto.CommentResponse;
import com.ayan.ticketboard.dto.CreateTicketRequest;
import com.ayan.ticketboard.dto.PageResponse;
import com.ayan.ticketboard.dto.StatusChangeResponse;
import com.ayan.ticketboard.dto.TicketDetail;
import com.ayan.ticketboard.dto.TicketSummary;
import com.ayan.ticketboard.dto.UpdateTicketRequest;
import com.ayan.ticketboard.model.Priority;
import com.ayan.ticketboard.model.TicketStatus;
import com.ayan.ticketboard.service.EmptyUpdateException;
import com.ayan.ticketboard.service.TicketNotFoundException;
import com.ayan.ticketboard.service.TicketService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(TicketController.class)
class TicketControllerTest {

    private static final Instant TIME = Instant.parse("2026-12-28T09:00:00Z");
    private static final String STATUS_MESSAGE = "status must be one of: OPEN, IN_PROGRESS, RESOLVED, CLOSED";
    private static final String PRIORITY_MESSAGE = "priority must be one of: LOW, MEDIUM, HIGH, URGENT";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TicketService ticketService;

    // ---- Normal use of every endpoint ----

    @Test
    void listReturnsOnePageOfTickets() throws Exception {
        TicketSummary summary = new TicketSummary(1L, "Title", TicketStatus.OPEN, Priority.HIGH, null, TIME, TIME);
        when(ticketService.listTickets(TicketStatus.OPEN, Priority.HIGH, "text", 1, 5))
                .thenReturn(new PageResponse<>(List.of(summary), 1, 5, 6, 2));

        mockMvc.perform(get("/api/tickets?status=OPEN&priority=HIGH&search=text&page=1&size=5"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "content": [{
                            "id": 1, "title": "Title", "status": "OPEN", "priority": "HIGH", "assignee": null,
                            "createdAt": "2026-12-28T09:00:00Z", "updatedAt": "2026-12-28T09:00:00Z"
                          }],
                          "page": 1, "size": 5, "totalElements": 6, "totalPages": 2
                        }
                        """));
    }

    @Test
    void listUsesDefaultsAndTreatsBlankFiltersAsNoFilter() throws Exception {
        mockMvc.perform(get("/api/tickets").param("status", " ").param("priority", ""))
                .andExpect(status().isOk());

        verify(ticketService).listTickets(null, null, null, 0, 10);
    }

    @Test
    void createReturns201WithLocationAndTheTicket() throws Exception {
        when(ticketService.createTicket(new CreateTicketRequest("Title", "Text", Priority.HIGH, "Meera")))
                .thenReturn(detail());

        postJson("/api/tickets",
                "{\"title\":\"Title\",\"description\":\"Text\",\"priority\":\"HIGH\",\"assignee\":\"Meera\"}")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/tickets/7"))
                .andExpect(jsonPath("$.id").value(7));
    }

    @Test
    void detailReturnsTicketWithCommentsAndHistory() throws Exception {
        when(ticketService.getTicket(7L)).thenReturn(detail());

        mockMvc.perform(get("/api/tickets/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Text"))
                .andExpect(jsonPath("$.comments[0].author").value("Asha"))
                .andExpect(jsonPath("$.statusHistory[0].oldStatus").value("OPEN"))
                .andExpect(jsonPath("$.statusHistory[0].newStatus").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.statusHistory[0].changedAt").value("2026-12-28T09:00:00Z"));
    }

    @Test
    void patchPassesTheGivenFieldsAndReturnsTheTicket() throws Exception {
        when(ticketService.updateTicket(7L, new UpdateTicketRequest(TicketStatus.IN_PROGRESS, null, "", "Asha")))
                .thenReturn(detail());

        patchJson("/api/tickets/7", "{\"status\":\"IN_PROGRESS\",\"assignee\":\"\",\"actor\":\"Asha\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7));
    }

    @Test
    void addCommentReturns201WithTheComment() throws Exception {
        when(ticketService.addComment(7L, new AddCommentRequest("Asha", "Hello")))
                .thenReturn(new CommentResponse(3L, "Asha", "Hello", TIME));

        postJson("/api/tickets/7/comments", "{\"author\":\"Asha\",\"body\":\"Hello\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.body").value("Hello"));
    }

    @Test
    void exportReturnsACsvAttachment() throws Exception {
        when(ticketService.exportTickets(TicketStatus.OPEN, Priority.LOW, "é")).thenReturn("ID,Title\r\n1,é\r\n");

        mockMvc.perform(get("/api/tickets/export").param("status", "OPEN").param("priority", "LOW")
                        .param("search", "é"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"tickets.csv\""))
                .andExpect(content().string("\uFEFFID,Title\r\n1,é\r\n"));
    }

    // ---- 400: body validation ----

    @Test
    void createWithoutTitleAndDescriptionListsBothFields() throws Exception {
        expectError(postJson("/api/tickets", "{\"title\":\"  \"}"), 400, "Bad Request", "/api/tickets")
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors[*].field", containsInAnyOrder("title", "description")))
                .andExpect(jsonPath("$.fieldErrors[*].message",
                        containsInAnyOrder("Title is required", "Description is required")));
        verifyNoInteractions(ticketService);
    }

    @Test
    void createWithTooLongTextListsEveryField() throws Exception {
        String body = "{\"title\":\"%s\",\"description\":\"%s\",\"assignee\":\"%s\"}"
                .formatted("t".repeat(121), "d".repeat(4001), "a".repeat(81));

        expectError(postJson("/api/tickets", body), 400, "Bad Request", "/api/tickets")
                .andExpect(jsonPath("$.fieldErrors[*].message", containsInAnyOrder(
                        "Title must be at most 120 characters",
                        "Description must be at most 4000 characters",
                        "Assignee must be at most 80 characters")));
    }

    @Test
    void createAcceptsTextOfExactlyTheMaximumLength() throws Exception {
        when(ticketService.createTicket(any())).thenReturn(detail());
        String body = "{\"title\":\"%s\",\"description\":\"%s\",\"assignee\":\"%s\"}"
                .formatted("t".repeat(120), "d".repeat(4000), "a".repeat(80));

        postJson("/api/tickets", body).andExpect(status().isCreated());
    }

    @Test
    void patchWithTooLongAssigneeAndActorIsRejected() throws Exception {
        String longName = "a".repeat(81);

        expectError(patchJson("/api/tickets/7", "{\"assignee\":\"" + longName + "\",\"actor\":\"" + longName + "\"}"),
                400, "Bad Request", "/api/tickets/7")
                .andExpect(jsonPath("$.fieldErrors[*].field", containsInAnyOrder("assignee", "actor")));
    }

    @Test
    void patchWithNothingToChangeIsRejected() throws Exception {
        when(ticketService.updateTicket(eq(7L), any())).thenThrow(new EmptyUpdateException());

        expectError(patchJson("/api/tickets/7", "{}"), 400, "Bad Request", "/api/tickets/7")
                .andExpect(jsonPath("$.message").value("Send at least one of: status, priority, assignee"))
                .andExpect(jsonPath("$.fieldErrors", hasSize(0)));
    }

    @Test
    void commentWithoutAuthorAndBodyIsRejected() throws Exception {
        expectError(postJson("/api/tickets/7/comments", "{\"author\":\"\",\"body\":\" \"}"),
                400, "Bad Request", "/api/tickets/7/comments")
                .andExpect(jsonPath("$.fieldErrors[*].message",
                        containsInAnyOrder("Author is required", "Comment is required")));
    }

    @Test
    void commentWithTooLongAuthorAndBodyIsRejected() throws Exception {
        String body = "{\"author\":\"%s\",\"body\":\"%s\"}".formatted("a".repeat(81), "b".repeat(2001));

        expectError(postJson("/api/tickets/7/comments", body), 400, "Bad Request", "/api/tickets/7/comments")
                .andExpect(jsonPath("$.fieldErrors[*].field", containsInAnyOrder("author", "body")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"DONE\"", "\"open\"", "\"\"", "1", "\"1\""})
    void unknownStatusInTheBodyListsTheAllowedValues(String value) throws Exception {
        expectError(patchJson("/api/tickets/7", "{\"status\":" + value + "}"), 400, "Bad Request", "/api/tickets/7")
                .andExpect(jsonPath("$.message").value(STATUS_MESSAGE))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("status"));
        verifyNoInteractions(ticketService);
    }

    @Test
    void unknownPriorityInTheBodyListsTheAllowedValues() throws Exception {
        expectError(postJson("/api/tickets", "{\"title\":\"a\",\"description\":\"b\",\"priority\":\"BIG\"}"),
                400, "Bad Request", "/api/tickets")
                .andExpect(jsonPath("$.message").value(PRIORITY_MESSAGE))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("priority"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"title\":", "", "null", "[]", "{\"title\":{}}"})
    void malformedOrMissingBodyIsRejected(String body) throws Exception {
        expectError(postJson("/api/tickets", body), 400, "Bad Request", "/api/tickets")
                .andExpect(jsonPath("$.message")
                        .value("Request body is missing or is not valid JSON for this request"))
                .andExpect(jsonPath("$.fieldErrors", hasSize(0)));
    }

    // ---- 400: values in the URL ----

    @ParameterizedTest
    @ValueSource(strings = {"/api/tickets", "/api/tickets/export"})
    void unknownFilterValueListsTheAllowedValues(String url) throws Exception {
        expectError(mockMvc.perform(get(url).param("status", "DONE")), 400, "Bad Request", url)
                .andExpect(jsonPath("$.message").value(STATUS_MESSAGE))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("status"));
        expectError(mockMvc.perform(get(url).param("priority", "BIG")), 400, "Bad Request", url)
                .andExpect(jsonPath("$.message").value(PRIORITY_MESSAGE))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("priority"));
    }

    @ParameterizedTest
    @CsvSource({
            "page, -1, page must be 0 or more",
            "size, 0, size must be between 1 and 100",
            "size, 101, size must be between 1 and 100"})
    void pageAndSizeOutOfRangeAreRejected(String name, String value, String message) throws Exception {
        expectError(mockMvc.perform(get("/api/tickets").param(name, value)), 400, "Bad Request", "/api/tickets")
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors", hasSize(1)))
                .andExpect(jsonPath("$.fieldErrors[0].field").value(name))
                .andExpect(jsonPath("$.fieldErrors[0].message").value(message));
    }

    @Test
    void pageThatIsNotANumberIsRejected() throws Exception {
        expectError(mockMvc.perform(get("/api/tickets?page=abc")), 400, "Bad Request", "/api/tickets")
                .andExpect(jsonPath("$.message").value("page must be a whole number"));
    }

    @Test
    void idThatIsNotANumberIsRejected() throws Exception {
        expectError(mockMvc.perform(get("/api/tickets/abc")), 400, "Bad Request", "/api/tickets/abc")
                .andExpect(jsonPath("$.message").value("id must be a whole number"));
    }

    // ---- 404, 405, 415, 500 ----

    @Test
    void unknownTicketGives404() throws Exception {
        when(ticketService.getTicket(99L)).thenThrow(new TicketNotFoundException(99L));

        expectError(mockMvc.perform(get("/api/tickets/99")), 404, "Not Found", "/api/tickets/99")
                .andExpect(jsonPath("$.message").value("Ticket 99 was not found"))
                .andExpect(jsonPath("$.fieldErrors", hasSize(0)));
    }

    @Test
    void unknownUrlGives404() throws Exception {
        expectError(mockMvc.perform(get("/api/nothing")), 404, "Not Found", "/api/nothing")
                .andExpect(jsonPath("$.message").value("This URL does not exist"));
    }

    @Test
    void wrongMethodGives405AndNamesTheAllowedMethods() throws Exception {
        expectError(mockMvc.perform(put("/api/tickets/7")), 405, "Method Not Allowed", "/api/tickets/7")
                .andExpect(header().string("Allow", containsString("PATCH")));
    }

    @Test
    void bodyThatIsNotJsonGives415() throws Exception {
        expectError(mockMvc.perform(post("/api/tickets").contentType(MediaType.TEXT_PLAIN).content("hello")),
                415, "Unsupported Media Type", "/api/tickets");
    }

    @Test
    void errorIsStillJsonWhenTheClientAsksForAnotherType() throws Exception {
        expectError(mockMvc.perform(get("/api/tickets/abc").accept(MediaType.TEXT_HTML)),
                400, "Bad Request", "/api/tickets/abc");
    }

    @Test
    void unexpectedProblemGives500WithoutDetails() throws Exception {
        when(ticketService.listTickets(any(), any(), any(), anyInt(), anyInt()))
                .thenThrow(new IllegalStateException("secret database detail"));

        expectError(mockMvc.perform(get("/api/tickets")), 500, "Internal Server Error", "/api/tickets")
                .andExpect(jsonPath("$.message").value("Something went wrong. Please try again later."))
                .andExpect(content().string(not(containsString("secret"))));
    }

    // ---- Helpers ----

    private ResultActions postJson(String url, String body) throws Exception {
        return mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions patchJson(String url, String body) throws Exception {
        return mockMvc.perform(patch(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    /** Checks the parts that every error response must have. */
    private ResultActions expectError(ResultActions result, int status, String error, String path)
            throws Exception {
        return result.andExpect(status().is(status))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.error").value(error))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.path").value(path))
                .andExpect(jsonPath("$.fieldErrors").isArray());
    }

    private TicketDetail detail() {
        return new TicketDetail(7L, "Title", "Text", TicketStatus.IN_PROGRESS, Priority.HIGH, "Meera", TIME, TIME,
                List.of(new CommentResponse(1L, "Asha", "Hello", TIME)),
                List.of(new StatusChangeResponse(1L, TicketStatus.OPEN, TicketStatus.IN_PROGRESS, "Asha", TIME)));
    }
}
