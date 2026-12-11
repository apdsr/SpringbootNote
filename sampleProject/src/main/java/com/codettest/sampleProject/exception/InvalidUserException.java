package com.codettest.sampleProject.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Thrown by the service when userName or email is missing or blank.
 * The global handler maps it to 400.
 *
 * Follow-up question:
 *
 * Q: Which HTTP request reaches this instead of @Valid?
 * A: PATCH with "userName": "  ". The PATCH record allows the field to be absent,
 *    so the blank check has to happen in the service.
 */
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class InvalidUserException extends RuntimeException {

    public InvalidUserException() {
        super("userName and email are required");
    }
}
