package com.codettest.sampleProject.utility;

import com.codettest.sampleProject.model.User;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Interview: one response shape for search, get-by-id, and create.
 *
 * Say this:
 * "from() is the only mapping from the row to the API. employeeCode is not a
 * column. It is EMP plus the id, so the prefix cannot drift from the id.
 * @JsonInclude(NON_NULL) drops a null field instead of writing \"field\": null."
 *
 * Follow-up questions:
 *
 * Q: Why not include addresses and roles?
 * A: from() would read LAZY collections, which needs an open session and adds
 *    queries. A detail endpoint that needs them should JOIN FETCH them and use
 *    a separate response type.
 *
 * Q: Why a record?
 * A: Immutable, with equals, hashCode, and toString generated. Jackson writes
 *    the components as JSON fields.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record UserResponse(String id, String employeeCode, String userName, String email) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), "EMP" + user.getId(), user.getUserName(), user.getEmail());
    }
}
