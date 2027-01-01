package com.smartRoute.Exceptions;

import com.smartRoute.dto.errorResponse;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.http.converter.HttpMessageNotReadableException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<errorResponse> unreadable(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().body(new errorResponse(
                400, "Bad Request", "Invalid request body. Check the field types and values."));
    }

    // Resource not found: 404
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<errorResponse> handleNotFound(
            ResourceNotFoundException ex) {

        errorResponse error = new errorResponse(
                404,
                "Not Found",
                ex.getMessage()
        );

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
    }

    // Invalid request data: 400
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<errorResponse> handleValidationErrors(
            MethodArgumentNotValidException ex) {

        String message = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .findFirst()
                .orElse("Invalid request data");

        errorResponse error = new errorResponse(
                400,
                "Bad Request",
                message
        );

        return ResponseEntity.badRequest().body(error);
    }

    // Invalid stored data or business state: 422
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<errorResponse> handleIllegalState(
            IllegalStateException ex) {

        errorResponse error = new errorResponse(
                422,
                "Unprocessable Entity",
                ex.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.UNPROCESSABLE_CONTENT)
                .body(error);
    }


    @ExceptionHandler(ExternalServiceException.class)
    public ResponseEntity<errorResponse> handleExternalServiceException(
            ExternalServiceException ex) {

        errorResponse error = new errorResponse(
                503,
                "Service Unavailable",
                ex.getMessage()
        );

        return new ResponseEntity<>(error, HttpStatus.SERVICE_UNAVAILABLE);
    }


    // Business rule violations: 400
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<errorResponse> handleBadRequest(
            IllegalArgumentException ex) {

        errorResponse error = new errorResponse(
                400,
                "Bad Request",
                ex.getMessage()
        );

        return ResponseEntity.badRequest().body(error);
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<errorResponse> handleEntityNotFound(
            EntityNotFoundException ex) {

        errorResponse error = new errorResponse(
                404,
                "Not Found",
                ex.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(error);
    }
}
