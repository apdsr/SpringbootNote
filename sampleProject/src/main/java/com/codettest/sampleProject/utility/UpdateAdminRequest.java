package com.codettest.sampleProject.utility;

import jakarta.validation.constraints.NotBlank;

/**
 * Body of PUT /admin/{id}. The id is the path, not this body.
 * PUT replaces the resource, so name is required.
 *
 * Follow-up question:
 *
 * Q: Why separate create, update, and patch records instead of one?
 * A: Each verb has different rules. Create needs the id, PUT forbids changing
 *    it, and PATCH allows missing fields. Validation groups on one record can
 *    do the same, but separate records are easier to read.
 */
public record UpdateAdminRequest(@NotBlank(message = "name is required") String name) {
}
