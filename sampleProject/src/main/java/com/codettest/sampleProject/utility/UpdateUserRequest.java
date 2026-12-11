package com.codettest.sampleProject.utility;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Body of PUT /api/users/{id}. PUT replaces the resource, so both fields are required.
 * The id stays the one in the path. The client cannot change it here.
 *
 * Follow-up question:
 *
 * Q: PUT to an id that does not exist. Create it or 404?
 * A: HTTP allows PUT to create. This API returns 404, because the service
 *    assigns user ids and a client should not invent one.
 */
public record UpdateUserRequest(
        @NotBlank(message = "userName is required") String userName,
        @NotBlank(message = "email is required") @Email(message = "email is invalid") String email) {
}
