package com.codettest.sampleProject.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * A role is shared by many users. The join table is owned by User.roles,
 * so this collection is the inverse side: mappedBy = "roles".
 *
 * equals and hashCode use name, the business key. A generated id is still
 * null before insert, so two new ADMIN roles would look identical in a Set
 * if equals used the id, and they would also look different from the same
 * role after it is saved.
 *
 * Follow-up questions:
 *
 * Q: The join table needs an extra column, such as assignedAt. What changes?
 * A: @ManyToMany cannot hold extra columns. Make UserRole an entity with
 *    two @ManyToOne fields, and map User and Role to it with @OneToMany.
 *
 * Q: Why is the table app_role?
 * A: ROLE is a keyword in some databases. The same reason User is app_user.
 */
@Entity
@Table(name = "app_role")
public class Role {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false, unique = true)
    private String name;

    @ManyToMany(mappedBy = "roles")
    private Set<User> users = new HashSet<>();

    public Role() {
    }

    public Role(String name) {
        this.name = name;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Set<User> getUsers() {
        return users;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Role role)) {
            return false;
        }
        return name != null && name.equals(role.name);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(name);
    }
}
