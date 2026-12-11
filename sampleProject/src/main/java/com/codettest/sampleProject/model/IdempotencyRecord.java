package com.codettest.sampleProject.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * One row per Idempotency-Key. The first POST claims the key. The completed
 * row stores the status, Location, and body so a retry returns that response
 * instead of creating again.
 *
 * status is null while the first request is still running.
 */
@Entity
@Table(name = "idempotency_record")
public class IdempotencyRecord {

    @Id
    private String idempotencyKey;

    private String fingerprint;

    private Integer status;

    private String location;

    @Column(length = 4000)
    private String body;

    public IdempotencyRecord() {
    }

    public IdempotencyRecord(String idempotencyKey, String fingerprint) {
        this.idempotencyKey = idempotencyKey;
        this.fingerprint = fingerprint;
    }

    public boolean isComplete() {
        return status != null;
    }

    public void complete(int status, String location, String body) {
        this.status = status;
        this.location = location;
        this.body = body;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getFingerprint() {
        return fingerprint;
    }

    public Integer getStatus() {
        return status;
    }

    public String getLocation() {
        return location;
    }

    public String getBody() {
        return body;
    }
}
