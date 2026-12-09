package br.projetosd.web.controller;

import br.projetosd.web.config.WebProperties;
import br.projetosd.web.service.BlockchainUnavailableException;
import br.projetosd.web.service.PropertyConflictException;
import br.projetosd.web.service.PropertyNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler {

    private final WebProperties webProperties;

    public ApiExceptionHandler(WebProperties webProperties) {
        this.webProperties = webProperties;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(IllegalArgumentException ex) {
        return build(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(PropertyNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(PropertyNotFoundException ex) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(PropertyConflictException.class)
    public ResponseEntity<Map<String, String>> handleConflict(PropertyConflictException ex) {
        return build(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(BlockchainUnavailableException.class)
    public ResponseEntity<Map<String, String>> handleUnavailable(BlockchainUnavailableException ex) {
        return build(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
    }

    private ResponseEntity<Map<String, String>> build(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of(
                "serverId", webProperties.getServerId(),
                "message", message != null ? message : status.getReasonPhrase()
        ));
    }
}
