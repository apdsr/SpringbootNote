package com.codettest.sampleProject.exception;

/**
 * The first request with this key has claimed the row and has not finished.
 * The retry must not start a second create. The handler maps this to 409.
 * The client waits and sends the same request again.
 */
public class IdempotencyInProgressException extends RuntimeException {

    public IdempotencyInProgressException() {
        super("A request with this Idempotency-Key is still in progress");
    }
}
