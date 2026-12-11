package com.codettest.sampleProject.service;

import com.codettest.sampleProject.exception.IdempotencyConflictException;
import com.codettest.sampleProject.exception.IdempotencyInProgressException;
import com.codettest.sampleProject.model.IdempotencyRecord;
import com.codettest.sampleProject.repository.IdempotencyRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.function.Supplier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Makes POST create safe to retry.
 *
 * Say this:
 * "GET, PUT, and DELETE are idempotent by the HTTP rules: repeating them does
 * not change the outcome. POST is not. A timeout after the server saved the
 * row makes the client retry, and a second POST would create a second row.
 *
 * The client sends Idempotency-Key, a unique value it generated, for example
 * a UUID. I hash the method, the path, and the body. The first call inserts
 * a row with that key, does the work, and stores the status, Location, and
 * body. The retry finds the row. The same hash returns the stored response
 * and does not call save. A different hash is 409, because the key was reused
 * for another operation.
 *
 * The insert happens before the work, in its own transaction, and the key is
 * the primary key. Two pods can both pass the first read. One insert wins.
 * The loser gets a constraint violation, reads the winner's row, and does not
 * create again. A row with a null status means the first call is still running,
 * so the retry gets 409 in progress instead of starting a second create.
 * If the work throws, I delete the row so a later retry can try again."
 *
 * Follow-up questions:
 *
 * Q: Why is the hash stored, not only the key?
 * A: A client bug can reuse a key for a different body. Returning the first
 *    response would look like success for the wrong operation. 409 forces the
 *    client to use a new key.
 *
 * Q: Why a separate transaction for the claim?
 * A: The row must be committed before the work, so the other request can see
 *    it. Catching a constraint violation inside the same transaction marks that
 *    transaction rollback-only, and the commit then fails.
 *
 * Q: How long do I keep the row?
 * A: Stripe keeps it for 24 hours. A scheduled job deletes old rows. Without
 *    an expiry the table grows forever, and a key can never be reused.
 *
 * Q: Is DELETE here idempotent?
 * A: The effect is. The row stays gone. The second call returns 404 because
 *    this API reports a missing resource. The status differs, the state does not.
 */
@Service
public class IdempotencyService {

    private final IdempotencyRepository repository;
    private final TransactionTemplate requiresNew;

    public IdempotencyService(IdempotencyRepository repository, PlatformTransactionManager transactions) {
        this.repository = repository;
        this.requiresNew = new TransactionTemplate(transactions);
        this.requiresNew.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** SHA-256 of method, path, and body. The same request always hashes the same. */
    public String fingerprint(String method, String path, String payload) {
        String source = method + "\n" + path + "\n" + payload;
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(source.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /**
     * Runs the action only when this key has not been seen.
     * A completed key returns the stored result and does not call the action.
     * The action and the stored response commit together. The claim is already
     * committed, so a failure deletes that row in a separate transaction.
     */
    @Transactional
    public IdempotentResult run(String key, String fingerprint, Supplier<IdempotentResult> action) {
        // Retry path. The key is already in the table.
        IdempotencyRecord existing = repository.findById(key).orElse(null);
        if (existing != null) {
            return stored(existing, fingerprint);
        }
        // First request. Commit the key before the work, with status still null.
        // Two callers can both miss the read above. The primary key lets only
        // one insert succeed. The other lands in the catch and does not create.
        try {
            requiresNew.executeWithoutResult(status ->
                    repository.saveAndFlush(new IdempotencyRecord(key, fingerprint)));
        } catch (DataIntegrityViolationException ex) {
            IdempotencyRecord winner = repository.findById(key).orElseThrow();
            return stored(winner, fingerprint);
        }

        try {
            // action is the controller's save + 201. It runs once.
            IdempotentResult result = action.get();
            // status, Location, and body are now on the row. The next retry
            // hits the first branch and returns this result.
            repository.findById(key).orElseThrow().complete(result.status(), result.location(), result.body());
            return result;
        } catch (RuntimeException ex) {
            // The create failed. Drop the key so a later retry may try again.
            // Leaving the row would make every retry a 409 in progress.
            requiresNew.executeWithoutResult(status -> repository.deleteById(key));
            throw ex;
        }
    }

    private IdempotentResult stored(IdempotencyRecord record, String fingerprint) {
        // Same key, different POST body. Do not return the first response.
        if (!record.getFingerprint().equals(fingerprint)) {
            throw new IdempotencyConflictException();
        }
        // status is null until complete() runs. The first call is still working.
        if (!record.isComplete()) {
            throw new IdempotencyInProgressException();
        }
        return new IdempotentResult(record.getStatus(), record.getLocation(), record.getBody());
    }
}
