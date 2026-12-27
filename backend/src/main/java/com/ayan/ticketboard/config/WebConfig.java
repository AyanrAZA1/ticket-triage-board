package com.ayan.ticketboard.config;

import com.ayan.ticketboard.model.Priority;
import com.ayan.ticketboard.model.TicketStatus;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Reads the status and priority query parameters. A blank value means "no filter", so it becomes null. */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addFormatters(FormatterRegistry registry) {
        registry.addConverter(String.class, TicketStatus.class,
                text -> text.isBlank() ? null : TicketStatus.valueOf(text.trim()));
        registry.addConverter(String.class, Priority.class,
                text -> text.isBlank() ? null : Priority.valueOf(text.trim()));
    }
}
