package com.ayan.ticketboard;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class TicketboardApplication {

    public static void main(String[] args) {
        // All times are UTC. Also, Windows can report India as "Asia/Calcutta", an old name that
        // some PostgreSQL servers refuse, and then the API could not connect.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(TicketboardApplication.class, args);
    }

}
