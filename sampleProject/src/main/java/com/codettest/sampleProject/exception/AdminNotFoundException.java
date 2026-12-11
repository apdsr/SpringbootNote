package com.codettest.sampleProject.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Thrown when an admin id has no row. The global handler turns this into a 404 ProblemDetail.
 *
 * Follow-up questions:
 *
 * Q: There is @ResponseStatus here and a handler in ApiExceptionHandler. Which wins?
 * A: The handler. @ExceptionHandler methods are tried first. @ResponseStatus is
 *    used by ResponseStatusExceptionResolver only when no handler matched.
 *    It still gives 404 if this is thrown from a controller with no advice.
 *
 * Q: Why a class per error instead of ResponseStatusException?
 * A: The service stays free of HTTP types, and a test can assert the exact type.
 *    ResponseStatusException puts the status in the service layer.
 *
 * Q: Why RuntimeException?
 * A: Unchecked, so no throws clause everywhere, and @Transactional rolls back on it.
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class AdminNotFoundException extends RuntimeException {

    public AdminNotFoundException(String id) {
        super("Admin not found: " + id);
    }
}
