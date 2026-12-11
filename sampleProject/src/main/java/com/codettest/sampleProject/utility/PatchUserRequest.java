package com.codettest.sampleProject.utility;

import jakarta.validation.constraints.Email;

/**
 * Body of PATCH /api/users/{id}. Null means the field was omitted.
 * @Email allows null, so an omitted email passes. A present email must be valid.
 *
 * Follow-up question:
 *
 * Q: Why not @NotBlank on userName here?
 * A: @NotBlank fails on null, so omitting the field would be rejected. PATCH
 *    must allow that. The service rejects a blank value that was actually sent.
 */
public record PatchUserRequest(
        String userName,
        @Email(message = "email is invalid") String email) {
}
