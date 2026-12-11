package com.codettest.sampleProject.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Thrown when a user id has no row, on GET, PUT, PATCH, or DELETE.
 * The global handler turns this into a 404 ProblemDetail.
 *
 * Follow-up question:
 *
 * Q: Does the message leak anything?
 * A: Only the id the client sent. Never put SQL or a stack trace in an
 *    exception message that becomes the response detail.
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class UserNotFoundException extends RuntimeException {

    public UserNotFoundException(String id) {
        super("User not found: " + id);
    }
}
