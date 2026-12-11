package com.codettest.sampleProject.service;

/** The HTTP result that was stored for an idempotency key. body is JSON text. */
public record IdempotentResult(int status, String location, String body) {
}
