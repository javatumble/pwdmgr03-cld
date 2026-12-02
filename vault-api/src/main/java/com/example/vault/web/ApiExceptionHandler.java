package com.example.vault.web;

import com.example.vault.service.NotFoundException;
import com.example.vault.service.VaultException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.NoHandlerFoundException;

/** The one place that turns exceptions into JSON error answers. */
@RestControllerAdvice
public class ApiExceptionHandler {

    private ResponseEntity<Map<String, Object>> body(HttpStatus status, String message, Map<String, String> fields) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("error", message);
        if (fields != null) {
            map.put("fields", fields);
        }
        return ResponseEntity.status(status).body(map);
    }

    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<Map<String, Object>> invalid(ValidationException ex) {
        return body(HttpStatus.BAD_REQUEST, ex.getMessage(), ex.getFields());
    }

    @ExceptionHandler(VaultException.class)
    public ResponseEntity<Map<String, Object>> userError(VaultException ex) {
        return body(HttpStatus.BAD_REQUEST, ex.getMessage(), null);
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<Map<String, Object>> notFound(NotFoundException ex) {
        return body(HttpStatus.NOT_FOUND, ex.getMessage(), null);
    }

    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<Map<String, Object>> noHandler() {
        return body(HttpStatus.NOT_FOUND, "No such API address.", null);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Map<String, Object>> wrongMethod() {
        return body(HttpStatus.METHOD_NOT_ALLOWED, "That method is not allowed here.", null);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<Map<String, Object>> wrongMediaType() {
        return body(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Send the body as application/json.", null);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, TypeMismatchException.class,
            MissingServletRequestParameterException.class})
    public ResponseEntity<Map<String, Object>> badRequest() {
        return body(HttpStatus.BAD_REQUEST, "The request is not valid.", null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> unexpected(Exception ex) {
        ex.printStackTrace(); // goes to the server log; the caller only sees a generic message
        return body(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error happened. Check the server log.", null);
    }
}
