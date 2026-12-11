package com.codettest.sampleProject.utility;

import com.codettest.sampleProject.service.IdempotentResult;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import org.springframework.http.ResponseEntity;

/**
 * Turns a stored result back into the HTTP response. The body is parsed so
 * Jackson writes the object, not a quoted JSON string.
 */
public final class IdempotentHttp {

    private IdempotentHttp() {
    }

    public static ResponseEntity<JsonNode> respond(IdempotentResult result, ObjectMapper objectMapper) {
        try {
            ResponseEntity.BodyBuilder response = ResponseEntity.status(result.status());
            if (result.location() != null) {
                response.location(URI.create(result.location()));
            }
            return response.body(objectMapper.readTree(result.body()));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Stored idempotent response is not JSON", ex);
        }
    }
}
