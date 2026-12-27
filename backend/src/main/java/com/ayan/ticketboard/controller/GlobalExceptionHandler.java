package com.ayan.ticketboard.controller;

import com.ayan.ticketboard.dto.ApiError;
import com.ayan.ticketboard.dto.FieldError;
import com.ayan.ticketboard.service.EmptyUpdateException;
import com.ayan.ticketboard.service.TicketNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import tools.jackson.databind.exc.MismatchedInputException;

/** Turns every exception into the same JSON error shape. */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static final String VALIDATION_FAILED = "Validation failed";

    /** A field in the request body broke a rule, for example a blank title. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleInvalidBody(MethodArgumentNotValidException ex,
            HttpServletRequest request) {
        List<FieldError> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldError(error.getField(), error.getDefaultMessage()))
                .toList();
        return respond(HttpStatus.BAD_REQUEST, VALIDATION_FAILED, fieldErrors, request);
    }

    /** A query parameter broke a rule, for example size=500. */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiError> handleInvalidParameter(HandlerMethodValidationException ex,
            HttpServletRequest request) {
        List<FieldError> fieldErrors = ex.getParameterValidationResults().stream()
                .map(result -> new FieldError(
                        result.getMethodParameter().getParameterName(),
                        result.getResolvableErrors().getFirst().getDefaultMessage()))
                .toList();
        return respond(HttpStatus.BAD_REQUEST, VALIDATION_FAILED, fieldErrors, request);
    }

    /** A value in the URL has the wrong type, for example status=DONE or an id of "abc". */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleWrongType(MethodArgumentTypeMismatchException ex,
            HttpServletRequest request) {
        Class<?> type = ex.getRequiredType();
        String message = type != null && type.isEnum()
                ? allowedValuesMessage(ex.getName(), type)
                : ex.getName() + " must be a whole number";
        return respondForField(ex.getName(), message, request);
    }

    /** The body is missing, is not JSON, or holds an unknown status or priority. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableBody(HttpMessageNotReadableException ex,
            HttpServletRequest request) {
        if (ex.getCause() instanceof MismatchedInputException cause
                && cause.getTargetType() != null && cause.getTargetType().isEnum()) {
            String field = cause.getPath().getLast().getPropertyName();
            return respondForField(field, allowedValuesMessage(field, cause.getTargetType()), request);
        }
        return respond(HttpStatus.BAD_REQUEST, "Request body is missing or is not valid JSON for this request",
                List.of(), request);
    }

    /** The query string cannot be decoded, for example search=%zz. */
    @ExceptionHandler(InvalidParameterException.class)
    public ResponseEntity<ApiError> handleBrokenQueryString(HttpServletRequest request) {
        return respond(HttpStatus.BAD_REQUEST, "The query string is not valid", List.of(), request);
    }

    @ExceptionHandler(EmptyUpdateException.class)
    public ResponseEntity<ApiError> handleEmptyUpdate(EmptyUpdateException ex, HttpServletRequest request) {
        return respond(HttpStatus.BAD_REQUEST, ex.getMessage(), List.of(), request);
    }

    @ExceptionHandler(TicketNotFoundException.class)
    public ResponseEntity<ApiError> handleTicketNotFound(TicketNotFoundException ex,
            HttpServletRequest request) {
        return respond(HttpStatus.NOT_FOUND, ex.getMessage(), List.of(), request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> handleUnknownUrl(HttpServletRequest request) {
        return respond(HttpStatus.NOT_FOUND, "This URL does not exist", List.of(), request);
    }

    /** Everything else: Spring's own request errors (405, 415 and similar), or a real bug (500). */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleOther(Exception ex, HttpServletRequest request) {
        if (ex instanceof ErrorResponse springError) {
            HttpStatus status = HttpStatus.valueOf(springError.getStatusCode().value());
            // The headers matter for 405: "Allow" tells the client which methods work.
            return respond(status, springError.getHeaders(), springError.getBody().getDetail(), List.of(), request);
        }
        log.error("Unexpected error for {} {}", request.getMethod(), request.getRequestURI(), ex);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong. Please try again later.",
                List.of(), request);
    }

    private String allowedValuesMessage(String field, Class<?> enumType) {
        String allowed = Arrays.stream(enumType.getEnumConstants())
                .map(Object::toString)
                .collect(Collectors.joining(", "));
        return field + " must be one of: " + allowed;
    }

    private ResponseEntity<ApiError> respondForField(String field, String message, HttpServletRequest request) {
        return respond(HttpStatus.BAD_REQUEST, message, List.of(new FieldError(field, message)), request);
    }

    private ResponseEntity<ApiError> respond(HttpStatus status, String message, List<FieldError> fieldErrors,
            HttpServletRequest request) {
        return respond(status, HttpHeaders.EMPTY, message, fieldErrors, request);
    }

    private ResponseEntity<ApiError> respond(HttpStatus status, HttpHeaders headers, String message,
            List<FieldError> fieldErrors, HttpServletRequest request) {
        ApiError body = new ApiError(Instant.now(), status.value(), status.getReasonPhrase(), message,
                request.getRequestURI(), fieldErrors);
        // JSON is set by hand so an error is still JSON when the client asked for another type.
        return ResponseEntity.status(status)
                .headers(headers)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body);
    }
}
