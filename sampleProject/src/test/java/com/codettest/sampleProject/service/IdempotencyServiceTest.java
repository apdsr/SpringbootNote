package com.codettest.sampleProject.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.codettest.sampleProject.exception.IdempotencyConflictException;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The real repository and H2. The supplier counts how many times the create runs.
 *
 * Follow-up question:
 *
 * Q: Why is the retry test NOT_SUPPORTED?
 * A: A failed run marks the surrounding test transaction rollback-only.
 *    Suspending it lets the key be deleted and the retry start clean.
 */
@DataJpaTest
@Import(IdempotencyService.class)
class IdempotencyServiceTest {

    @Autowired
    private IdempotencyService idempotencyService;

    /** The second call returns the stored result and does not run the create. */
    @Test
    void sameKeyAndBody_runsTheActionOnce() {
        AtomicInteger calls = new AtomicInteger();
        IdempotentResult first = idempotencyService.run("key-1", "hash-a", () -> {
            calls.incrementAndGet();
            return new IdempotentResult(201, "http://localhost/admin/1", "{\"id\":\"1\"}");
        });
        IdempotentResult second = idempotencyService.run("key-1", "hash-a", () -> {
            calls.incrementAndGet();
            return new IdempotentResult(201, "http://localhost/admin/2", "{\"id\":\"2\"}");
        });

        assertEquals(1, calls.get());
        assertEquals("{\"id\":\"1\"}", second.body());
        assertEquals(first.location(), second.location());
    }

    /** A reused key with another hash is rejected and does not create. */
    @Test
    void sameKeyDifferentBody_isConflictAndDoesNotRun() {
        idempotencyService.run("key-2", "hash-a", () ->
                new IdempotentResult(201, "http://localhost/admin/1", "{\"id\":\"1\"}"));

        AtomicInteger calls = new AtomicInteger();
        assertThrows(IdempotencyConflictException.class, () ->
                idempotencyService.run("key-2", "hash-b", () -> {
                    calls.incrementAndGet();
                    return new IdempotentResult(201, "http://localhost/admin/9", "{}");
                }));
        assertEquals(0, calls.get());
    }

    /** The failed attempt deletes the claim, so the retry is allowed to create. */
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void failedAction_releasesTheKey() {
        assertThrows(IllegalStateException.class, () ->
                idempotencyService.run("key-3", "hash-a", () -> {
                    throw new IllegalStateException("database down");
                }));

        IdempotentResult retried = idempotencyService.run("key-3", "hash-a", () ->
                new IdempotentResult(201, "http://localhost/admin/3", "{\"id\":\"3\"}"));
        assertEquals(201, retried.status());
    }
}
