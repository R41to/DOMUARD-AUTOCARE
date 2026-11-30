package com.iacademy.pms.exception;

import java.util.LinkedHashMap;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ExceptionHandlers {
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ExceptionResponses> status(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode()).body(ExceptionResponses.of(
                ex.getStatusCode().value(), ex.getReason()));
    }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ExceptionResponses> validation(MethodArgumentNotValidException ex) {
        var fields = new LinkedHashMap<String, String>();
        ex.getBindingResult().getFieldErrors().forEach(e -> fields.putIfAbsent(e.getField(), e.getDefaultMessage()));
        return ResponseEntity.badRequest().body(new ExceptionResponses(400, "Check the request fields",
                System.currentTimeMillis(), fields));
    }
    /**
     * Raised instead of MethodArgumentNotValidException when the handler also validates a path variable
     * (e.g. {@code @PathVariable @Min(1) long id} next to {@code @Valid @RequestBody}). Keep the field errors
     * so the front end can show them next to the right inputs.
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ExceptionResponses> methodValidation(HandlerMethodValidationException ex) {
        var fields = new LinkedHashMap<String, String>();
        ex.getParameterValidationResults().forEach(result -> {
            if (result instanceof ParameterErrors errors) {
                errors.getFieldErrors().forEach(e -> fields.putIfAbsent(e.getField(), e.getDefaultMessage()));
            } else {
                String name = result.getMethodParameter().getParameterName();
                result.getResolvableErrors().forEach(e -> fields.putIfAbsent(name == null ? "request" : name, e.getDefaultMessage()));
            }
        });
        if (fields.isEmpty()) return reply(HttpStatus.BAD_REQUEST, "Invalid request body or parameter");
        return ResponseEntity.badRequest().body(new ExceptionResponses(400, "Check the request fields",
                System.currentTimeMillis(), fields));
    }
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            ConstraintViolationException.class})
    public ResponseEntity<ExceptionResponses> badRequest(Exception ex) {
        return reply(HttpStatus.BAD_REQUEST, "Invalid request body or parameter");
    }
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ExceptionResponses> authentication(AuthenticationException ex) {
        return reply(HttpStatus.UNAUTHORIZED, "Invalid email or password");
    }
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ExceptionResponses> denied(AccessDeniedException ex) {
        return reply(HttpStatus.FORBIDDEN, "You do not have permission for this action");
    }
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ExceptionResponses> conflict(DataIntegrityViolationException ex) {
        return reply(HttpStatus.CONFLICT, "The record conflicts with existing data");
    }
    private ResponseEntity<ExceptionResponses> reply(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(ExceptionResponses.of(status.value(), message));
    }
}
