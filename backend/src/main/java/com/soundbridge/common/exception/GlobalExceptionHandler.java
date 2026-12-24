package com.soundbridge.common.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * One error shape for every API failure, the same one Spring Boot uses by default:
 * {@code { timestamp, status, error, message, path }}. Never a stack trace or provider response body.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Unparseable JSON body, or a path/query value of the wrong type (e.g. a malformed UUID). */
    @ExceptionHandler({HttpMessageNotReadableException.class, TypeMismatchException.class})
    ResponseEntity<Map<String, Object>> badInput(Exception e, HttpServletRequest req) {
        return body(HttpStatus.BAD_REQUEST, "The request was malformed.", req);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, Object>> invalid(MethodArgumentNotValidException e, HttpServletRequest req) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + " " + f.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return body(HttpStatus.BAD_REQUEST, message, req);
    }

    /** A music service rejected a call made on the user's behalf. */
    @ExceptionHandler(RestClientResponseException.class)
    ResponseEntity<Map<String, Object>> upstream(RestClientResponseException e, HttpServletRequest req) {
        log.warn("Provider call failed on {}: {} {}", req.getRequestURI(), e.getStatusCode(), e.getResponseBodyAsString());
        String message = e.getStatusCode().value() == 401
                ? "The music service rejected your login. Reconnect the account and try again."
                : "The music service returned an error (" + e.getStatusCode().value() + ").";
        return body(HttpStatus.BAD_GATEWAY, message, req);
    }

    /**
     * Everything else. ResponseStatusException and Spring MVC's own errors (404, 405, 415...) implement
     * ErrorResponse and keep their status; they're dispatched here because Spring ranks handlers by
     * class distance, and a handler declared on the ErrorResponse interface would lose to this one.
     */
    @ExceptionHandler(Exception.class)
    ResponseEntity<Map<String, Object>> unexpected(Exception e, HttpServletRequest req) {
        if (e instanceof ErrorResponse er) {
            String message = e instanceof ResponseStatusException rse ? rse.getReason() : er.getBody().getDetail();
            return body(er.getStatusCode(), message, req);
        }
        log.error("Unhandled error on {}", req.getRequestURI(), e);
        return body(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong on our side.", req);
    }

    private static ResponseEntity<Map<String, Object>> body(HttpStatusCode status, String message, HttpServletRequest req) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", status.value());
        HttpStatus known = HttpStatus.resolve(status.value());
        body.put("error", known == null ? "" : known.getReasonPhrase());
        body.put("message", message == null ? "" : message);
        body.put("path", req.getRequestURI());
        return ResponseEntity.status(status).body(body);
    }
}
