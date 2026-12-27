package com.ayan.ticketboard.dto;

import java.time.Instant;
import java.util.List;

/** The one JSON shape used for every error. */
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        List<FieldError> fieldErrors) {
}
