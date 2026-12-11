package com.codettest.sampleProject.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/**
 * One admin row. The client supplies the id; it is not generated.
 *
 * The no-arg constructor is required by JPA.
 * The API does not bind this class from JSON. CreateAdminRequest is the request body.
 *
 * Follow-up questions:
 *
 * Q: Why does JPA need the no-arg constructor?
 * A: Hibernate creates the object by reflection and then sets the fields.
 *    It also subclasses the entity to build lazy proxies. It can be protected.
 *
 * Q: Which id generation strategies exist?
 * A: IDENTITY uses the database auto-increment. It needs the INSERT to get the
 *    id, so Hibernate cannot batch inserts. SEQUENCE gets ids ahead of time and
 *    allows batching. UUID needs no round trip. Here the client supplies the id.
 *
 * Q: Should an entity override equals and hashCode?
 * A: Only with care. Admin does not, so identity equality applies inside one
 *    persistence context. Role overrides them on a business key because roles
 *    are kept in a Set before they have an id.
 *
 * Q: Why not Lombok @Data on an entity?
 * A: Its toString and hashCode read every field, including lazy associations.
 *    That can run queries, throw LazyInitializationException, or recurse.
 */
@Entity
public class Admin {

    @Id
    private String id;
    private String name;

    public Admin() {
    }

    public Admin(String id, String name) {
        this.id = id;
        this.name = name;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}
