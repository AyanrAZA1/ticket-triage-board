package com.ayan.ticketboard.integration;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** The tests delete tickets, so they must never reach a real database. */
@SpringBootTest
@ActiveProfiles("postgres")
class PostgresProfileIsSafeInTestsTest {

    @Autowired
    private DataSource dataSource;

    @Test
    void testsStayInMemoryEvenWithThePostgresProfile() throws Exception {
        try (var connection = dataSource.getConnection()) {
            assertThat(connection.getMetaData().getURL()).startsWith("jdbc:h2:mem:");
        }
    }
}
