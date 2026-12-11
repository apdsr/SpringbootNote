package com.codettest.sampleProject.utility;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Interview: body of POST /api/users. Not the User entity.
 *
 * Say this:
 * "@NotBlank rejects null, empty, and whitespace. @Email checks the shape,
 * and it allows null, so I pair it with @NotBlank. @Valid on the controller
 * parameter is what runs these checks. Without @Valid they are ignored.
 * The JSON names are userName and email. The old user_name key lived on the
 * entity because of @JsonProperty. The API contract is this record now."
 *
 * Follow-up question:
 *
 * Q: Why is there no id in the create request?
 * A: The service assigns it. A client-chosen id could collide with another
 *    user or guess someone else's id.
 */
public record CreateUserRequest(
        @NotBlank(message = "userName is required") String userName,
        @NotBlank(message = "email is required") @Email(message = "email is invalid") String email) {
}
