package com.codettest.sampleProject.utility;

import com.codettest.sampleProject.model.Admin;

/**
 * Interview: response DTO. The client sees only the fields this record declares.
 *
 * Say this:
 * "from() is the only mapping from the entity to the API. If the entity later
 * gains a password hash or an internal flag, it is not returned unless I add
 * it here. Create and get return the same type, so the client parses one shape."
 *
 * Follow-up question:
 *
 * Q: Hand-written from() or MapStruct?
 * A: Hand-written for a few fields. MapStruct generates the mapping at compile
 *    time and reports an unmapped field, which helps once there are many DTOs.
 */
public record AdminResponse(String id, String name) {

    public static AdminResponse from(Admin admin) {
        return new AdminResponse(admin.getId(), admin.getName());
    }
}
