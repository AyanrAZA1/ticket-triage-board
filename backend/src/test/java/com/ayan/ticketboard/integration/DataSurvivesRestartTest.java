package com.ayan.ticketboard.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.ayan.ticketboard.TicketboardApplication;
import com.ayan.ticketboard.dto.AddCommentRequest;
import com.ayan.ticketboard.dto.CreateTicketRequest;
import com.ayan.ticketboard.dto.TicketDetail;
import com.ayan.ticketboard.dto.UpdateTicketRequest;
import com.ayan.ticketboard.model.TicketStatus;
import com.ayan.ticketboard.service.TicketService;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

class DataSurvivesRestartTest {

    @TempDir
    private Path folder;

    @Test
    void ticketCommentAndHistoryAreStillThereAfterARestart() {
        Long id;
        try (ConfigurableApplicationContext firstRun = startApp()) {
            TicketService service = firstRun.getBean(TicketService.class);
            id = service.createTicket(new CreateTicketRequest("Keep me", "Text", null, null)).id();
            service.addComment(id, new AddCommentRequest("Asha", "Hello"));
            service.updateTicket(id, new UpdateTicketRequest(TicketStatus.CLOSED, null, null, "Asha"));
        }

        try (ConfigurableApplicationContext secondRun = startApp()) {
            TicketDetail ticket = secondRun.getBean(TicketService.class).getTicket(id);

            assertThat(ticket.title()).isEqualTo("Keep me");
            assertThat(ticket.status()).isEqualTo(TicketStatus.CLOSED);
            assertThat(ticket.comments()).hasSize(1);
            assertThat(ticket.statusHistory()).hasSize(1);
        }
    }

    private ConfigurableApplicationContext startApp() {
        return new SpringApplicationBuilder(TicketboardApplication.class)
                .web(WebApplicationType.NONE)
                .run("--spring.datasource.url=jdbc:h2:file:" + folder.resolve("ticketboard").toAbsolutePath());
    }
}
