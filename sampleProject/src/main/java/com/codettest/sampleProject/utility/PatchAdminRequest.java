package com.codettest.sampleProject.utility;

/**
 * Body of PATCH /admin/{id}. A missing name means "leave the column as it is".
 * There is no @NotBlank: it fails on null, so it would reject a PATCH that
 * omits name. The service rejects a blank name that was actually sent.
 */
public record PatchAdminRequest(String name) {
}
