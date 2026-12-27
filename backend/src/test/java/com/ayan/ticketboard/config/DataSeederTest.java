package com.ayan.ticketboard.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.ayan.ticketboard.model.Priority;
import com.ayan.ticketboard.model.Ticket;
import com.ayan.ticketboard.model.TicketStatus;
import com.ayan.ticketboard.repository.CommentRepository;
import com.ayan.ticketboard.repository.StatusChangeRepository;
import com.ayan.ticketboard.repository.TicketRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.transaction.annotation.Transactional;

/** Seeding is off in tests, so the seeder is created and run by hand here. */
@SpringBootTest
@Transactional
class DataSeederTest {

    @Autowired
    private TicketRepository ticketRepository;
    @Autowired
    private CommentRepository commentRepository;
    @Autowired
    private StatusChangeRepository statusChangeRepository;
    @Autowired
    private ApplicationContext context;

    private DataSeeder seeder;

    @BeforeEach
    void setUp() {
        seeder = new DataSeeder(ticketRepository, commentRepository, statusChangeRepository);
    }

    @Test
    void emptyDatabaseGetsTwelveTicketsCoveringEveryStatusAndPriority() {
        seeder.afterSingletonsInstantiated();

        List<Ticket> tickets = ticketRepository.findAll();
        assertThat(tickets).hasSize(12);
        assertThat(tickets).extracting(Ticket::getStatus).contains(TicketStatus.values());
        assertThat(tickets).extracting(Ticket::getPriority).contains(Priority.values());
        assertThat(tickets).allMatch(ticket -> ticket.getCreatedAt().isBefore(Instant.now()));
        assertThat(tickets).allMatch(ticket -> !ticket.getUpdatedAt().isBefore(ticket.getCreatedAt()));
        assertThat(commentRepository.count()).isPositive();
        assertThat(statusChangeRepository.count()).isPositive();
    }

    @Test
    void secondRunAddsNothing() {
        seeder.afterSingletonsInstantiated();
        seeder.afterSingletonsInstantiated();

        assertThat(ticketRepository.count()).isEqualTo(12);
    }

    @Test
    void existingDataIsLeftAlone() {
        ticketRepository.save(new Ticket("Mine", "Text", Priority.LOW, null, Instant.now()));

        seeder.afterSingletonsInstantiated();

        assertThat(ticketRepository.count()).isEqualTo(1);
    }

    @Test
    void seederIsNotStartedWhenSeedingIsTurnedOff() {
        assertThat(context.getBeanNamesForType(DataSeeder.class)).isEmpty();
    }
}
