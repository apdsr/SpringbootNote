package com.codettest.sampleProject.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Thrown by the service when id or name is missing. The global handler maps it to 400.
 *
 * Follow-up question:
 *
 * Q: An HTTP call with a blank name reaches which check first?
 * A: @Valid on the request record, so the client gets MethodArgumentNotValidException
 *    with a field list. This exception is the backup for callers that skip HTTP.
 */
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class InvalidAdminException extends RuntimeException {

    public InvalidAdminException() {
        super("id and name are required");
    }
}
