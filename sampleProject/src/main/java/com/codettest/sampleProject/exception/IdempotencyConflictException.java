package com.codettest.sampleProject.exception;

/**
 * The same Idempotency-Key was sent with a different request body.
 * The handler maps this to 409. Replaying would return the wrong resource.
 */
public class IdempotencyConflictException extends RuntimeException {

    public IdempotencyConflictException() {
        super("This Idempotency-Key was already used for a different request");
    }
}
