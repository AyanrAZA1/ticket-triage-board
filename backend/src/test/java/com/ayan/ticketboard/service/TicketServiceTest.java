package com.ayan.ticketboard.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ayan.ticketboard.dto.AddCommentRequest;
import com.ayan.ticketboard.dto.CommentResponse;
import com.ayan.ticketboard.dto.CreateTicketRequest;
import com.ayan.ticketboard.dto.TicketDetail;
import com.ayan.ticketboard.dto.UpdateTicketRequest;
import com.ayan.ticketboard.model.Comment;
import com.ayan.ticketboard.model.Priority;
import com.ayan.ticketboard.model.StatusChange;
import com.ayan.ticketboard.model.Ticket;
import com.ayan.ticketboard.model.TicketStatus;
import com.ayan.ticketboard.repository.CommentRepository;
import com.ayan.ticketboard.repository.StatusChangeRepository;
import com.ayan.ticketboard.repository.TicketRepository;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TicketServiceTest {

    private static final Instant CREATED = Instant.parse("2026-01-01T10:00:00Z");

    @Mock
    private TicketRepository ticketRepository;
    @Mock
    private CommentRepository commentRepository;
    @Mock
    private StatusChangeRepository statusChangeRepository;

    private TicketService service;

    @BeforeEach
    void setUp() {
        service = new TicketService(ticketRepository, commentRepository, statusChangeRepository, new CsvExporter());
    }

    @Test
    void newTicketStartsOpenWithMediumPriorityAndTrimmedText() {
        saveReturnsTheSameTicket();

        TicketDetail ticket = service.createTicket(new CreateTicketRequest("  Title ", " Text  ", null, "  Meera "));

        assertThat(ticket.title()).isEqualTo("Title");
        assertThat(ticket.description()).isEqualTo("Text");
        assertThat(ticket.assignee()).isEqualTo("Meera");
        assertThat(ticket.status()).isEqualTo(TicketStatus.OPEN);
        assertThat(ticket.priority()).isEqualTo(Priority.MEDIUM);
        assertThat(ticket.createdAt()).isEqualTo(ticket.updatedAt());
    }

    @Test
    void newTicketKeepsTheGivenPriorityAndBlankAssigneeMeansNobody() {
        saveReturnsTheSameTicket();

        TicketDetail ticket = service.createTicket(new CreateTicketRequest("Title", "Text", Priority.URGENT, "  "));

        assertThat(ticket.priority()).isEqualTo(Priority.URGENT);
        assertThat(ticket.assignee()).isNull();
    }

    @Test
    void zeroCharacterIsRemovedBecausePostgresCannotStoreIt() {
        saveReturnsTheSameTicket();

        TicketDetail ticket = service.createTicket(new CreateTicketRequest("a\u0000b", "Text", null, null));

        assertThat(ticket.title()).isEqualTo("ab");
    }

    @Test
    void statusChangeIsSavedInTheHistoryWithTheActor() {
        Ticket ticket = existingTicket();

        service.updateTicket(1L, new UpdateTicketRequest(TicketStatus.IN_PROGRESS, null, null, " Asha "));

        ArgumentCaptor<StatusChange> saved = ArgumentCaptor.forClass(StatusChange.class);
        verify(statusChangeRepository).save(saved.capture());
        assertThat(saved.getValue().getTicket()).isSameAs(ticket);
        assertThat(saved.getValue().getOldStatus()).isEqualTo(TicketStatus.OPEN);
        assertThat(saved.getValue().getNewStatus()).isEqualTo(TicketStatus.IN_PROGRESS);
        assertThat(saved.getValue().getActor()).isEqualTo("Asha");
        assertThat(ticket.getStatus()).isEqualTo(TicketStatus.IN_PROGRESS);
        assertThat(ticket.getUpdatedAt()).isAfter(CREATED).isEqualTo(saved.getValue().getChangedAt());
    }

    @Test
    void blankActorBecomesSupportAgent() {
        existingTicket();

        service.updateTicket(1L, new UpdateTicketRequest(TicketStatus.CLOSED, null, null, " "));

        ArgumentCaptor<StatusChange> saved = ArgumentCaptor.forClass(StatusChange.class);
        verify(statusChangeRepository).save(saved.capture());
        assertThat(saved.getValue().getActor()).isEqualTo("Support agent");
    }

    @Test
    void sendingTheCurrentStatusWritesNoHistoryAndKeepsUpdatedAt() {
        Ticket ticket = existingTicket();

        service.updateTicket(1L, new UpdateTicketRequest(TicketStatus.OPEN, null, null, null));

        verify(statusChangeRepository, never()).save(any());
        assertThat(ticket.getUpdatedAt()).isEqualTo(CREATED);
    }

    @Test
    void changingOnlyThePriorityLeavesTheRestAndWritesNoHistory() {
        Ticket ticket = existingTicket();

        service.updateTicket(1L, new UpdateTicketRequest(null, Priority.HIGH, null, null));

        assertThat(ticket.getPriority()).isEqualTo(Priority.HIGH);
        assertThat(ticket.getStatus()).isEqualTo(TicketStatus.OPEN);
        assertThat(ticket.getAssignee()).isEqualTo("Meera");
        assertThat(ticket.getUpdatedAt()).isAfter(CREATED);
        verify(statusChangeRepository, never()).save(any());
    }

    @Test
    void emptyAssigneeRemovesTheAssignee() {
        Ticket ticket = existingTicket();

        service.updateTicket(1L, new UpdateTicketRequest(null, null, "", null));

        assertThat(ticket.getAssignee()).isNull();
        assertThat(ticket.getUpdatedAt()).isAfter(CREATED);
    }

    @Test
    void updateWithOnlyAnActorIsRejected() {
        assertThatThrownBy(() -> service.updateTicket(1L, new UpdateTicketRequest(null, null, null, "Asha")))
                .isInstanceOf(EmptyUpdateException.class);
        verifyNoInteractions(ticketRepository);
    }

    @Test
    void commentIsTrimmedAndMovesUpdatedAt() {
        Ticket ticket = existingTicket();
        when(commentRepository.save(any(Comment.class))).thenAnswer(call -> call.getArgument(0));

        CommentResponse comment = service.addComment(1L, new AddCommentRequest(" Asha ", " Hello "));

        assertThat(comment.author()).isEqualTo("Asha");
        assertThat(comment.body()).isEqualTo("Hello");
        assertThat(ticket.getUpdatedAt()).isEqualTo(comment.createdAt()).isAfter(CREATED);
    }

    @Test
    void unknownTicketIsReportedForReadUpdateAndComment() {
        when(ticketRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getTicket(99L))
                .isInstanceOf(TicketNotFoundException.class)
                .hasMessage("Ticket 99 was not found");
        assertThatThrownBy(() -> service.updateTicket(99L,
                new UpdateTicketRequest(TicketStatus.OPEN, null, null, null)))
                .isInstanceOf(TicketNotFoundException.class);
        assertThatThrownBy(() -> service.addComment(99L, new AddCommentRequest("Asha", "Hello")))
                .isInstanceOf(TicketNotFoundException.class);
    }

    private Ticket existingTicket() {
        Ticket ticket = new Ticket("Title", "Text", Priority.LOW, "Meera", CREATED);
        when(ticketRepository.findById(1L)).thenReturn(Optional.of(ticket));
        return ticket;
    }

    private void saveReturnsTheSameTicket() {
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(call -> call.getArgument(0));
    }
}
