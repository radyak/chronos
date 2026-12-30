package net.fvogel.chronos.commons.rest.exceptionhandling;

import jakarta.servlet.http.HttpServletRequest;
import net.fvogel.chronos.commons.exception.ConflictingDataException;
import net.fvogel.chronos.commons.exception.InvalidDataException;
import net.fvogel.chronos.commons.exception.InvalidParameterException;
import net.fvogel.chronos.commons.exception.NotFoundException;
import net.fvogel.chronos.commons.exception.RemoteServiceException;
import net.fvogel.chronos.commons.exception.RemoteServiceUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestControllerAdvice
public class RestExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(RestExceptionHandler.class);

    @ExceptionHandler(ConflictingDataException.class)
    public ResponseEntity<ErrorResponse> handleDataConflict(ConflictingDataException ex, HttpServletRequest req) {
        logger.debug("Encountered conflicting data: {}", ex.getMessage(), ex);
        ErrorResponse err = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                ex.getMessage() != null ? ex.getMessage() : "Data conflict",
                req.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(err);
    }

    @ExceptionHandler(InvalidDataException.class)
    public ResponseEntity<ErrorResponse> handleInvalidData(InvalidDataException ex, HttpServletRequest req) {
        logger.debug("Encountered invalid data: {}", ex.getMessage(), ex);
        ErrorResponse err = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ex.getMessage() != null ? ex.getMessage() : "Received invalid data",
                req.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(err);
    }

    @ExceptionHandler(InvalidParameterException.class)
    public ResponseEntity<ErrorResponse> handleInvalidParameter(InvalidParameterException ex, HttpServletRequest req) {
        logger.debug("Encountered invalid parameter: {}", ex.getMessage(), ex);
        ErrorResponse err = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ex.getMessage() != null ? ex.getMessage() : "Received invalid parameter",
                req.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(err);
    }

    /**
     * The exception's message is never returned: it is written by the JSON parser and exposes internal class and
     * package names.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleJsonParsingError(HttpMessageNotReadableException ex, HttpServletRequest req) {
        logger.debug("Encountered invalid body: {}", ex.getMessage(), ex);
        ErrorResponse err = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                "Received invalid body",
                req.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(err);
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(NotFoundException ex, HttpServletRequest req) {
        logger.debug("Resource not found: {}", ex.getMessage(), ex);
        return toResponse(HttpStatus.NOT_FOUND, ex.getMessage() != null ? ex.getMessage() : "Resource not found", req);
    }

    /**
     * Thrown by Spring MVC for a path without handler. Its message names the path only, but is not returned anyway.
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException ex, HttpServletRequest req) {
        logger.debug("No handler for path: {}", ex.getMessage());
        return toResponse(HttpStatus.NOT_FOUND, "Resource not found", req);
    }

    /**
     * The exception's message is never returned: it may name internal hosts or contain the remote's error body.
     */
    @ExceptionHandler(RemoteServiceException.class)
    public ResponseEntity<ErrorResponse> handleRemoteServiceError(RemoteServiceException ex, HttpServletRequest req) {
        logger.warn("Remote service failed for request {}: {}", req.getRequestURI(), ex.getMessage(), ex);
        return toResponse(HttpStatus.BAD_GATEWAY, "A remote service failed", req);
    }

    /**
     * The exception's message is never returned: it may name internal hosts.
     */
    @ExceptionHandler(RemoteServiceUnavailableException.class)
    public ResponseEntity<ErrorResponse> handleRemoteServiceUnavailable(RemoteServiceUnavailableException ex, HttpServletRequest req) {
        logger.warn("Remote service unavailable for request {}: {}", req.getRequestURI(), ex.getMessage(), ex);
        return toResponse(HttpStatus.SERVICE_UNAVAILABLE, "A remote service is unavailable", req);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleDataValidationError(MethodArgumentNotValidException ex, HttpServletRequest req) {
        logger.debug("Encountered error while validating data: {}", ex.getMessage(), ex);
        List<ErrorResponseErrorDetail> errors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(this::mapFieldError)
                .toList();

        ErrorResponse err = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                errors,
                "Data is not valid",
                req.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(err);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleAll(Exception ex, HttpServletRequest req) {
        logger.error("Unhandled error for request {}: {}", req.getRequestURI(), ex.getMessage(), ex);
        ErrorResponse err = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase(),
                "An unexpected error occurred. Please contact support.",
                req.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(err);
    }

    private ResponseEntity<ErrorResponse> toResponse(HttpStatus status, String message, HttpServletRequest req) {
        ErrorResponse err = new ErrorResponse(
                LocalDateTime.now(),
                status.value(),
                status.getReasonPhrase(),
                message,
                req.getRequestURI()
        );
        return ResponseEntity.status(status).body(err);
    }

    private ErrorResponseErrorDetail mapFieldError(FieldError error) {
        Map<String, Object> params = new HashMap<>();

        // For @Size, the arguments are the field name and the two bounds
        Object[] args = error.getArguments();
        if ("Size".equals(error.getCode())
                && args != null && args.length >= 3
                && args[1] instanceof Integer first && args[2] instanceof Integer second) {
            params.put("min", Math.min(first, second));
            params.put("max", Math.max(first, second));
        }

        return new ErrorResponseErrorDetail(
                error.getField(),
                error.getCode(),
                error.getDefaultMessage(),
                params
        );
    }

}
