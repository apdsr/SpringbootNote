package com.codettest.sampleProject.model;

import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * Many addresses belong to one user. This side owns the foreign key.
 *
 * Say this:
 * "@ManyToOne is the owning side. @JoinColumn names the column user_id on
 * this table. The default fetch is EAGER, which loads the User every time an
 * Address is loaded. I set LAZY. optional = false means the foreign key is
 * not null: an address without a user is not a valid row.
 *
 * @GeneratedValue(UUID) is for a child the client does not name. User.id is
 * different: the service assigns that one.
 * @Enumerated(STRING) stores HOME, not 0."
 *
 * Follow-up questions:
 *
 * Q: optional = false on @ManyToOne and nullable = false on @JoinColumn. Same thing?
 * A: No. nullable = false is the DDL: the column is NOT NULL. optional = false
 *    tells Hibernate the relation always exists, so it can use an inner join
 *    and reject a null before it reaches the database.
 *
 * Q: Why is there no setter for type, street, or city?
 * A: Hibernate sets fields directly because @Id is on a field. Setters are
 *    only needed for code that changes the row. Fewer setters, fewer ways to
 *    put the object in a bad state.
 */
@Entity
public class Address {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Enumerated(EnumType.STRING)
    private AddressType type;

    private String street;

    @Embedded
    private City city;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    public Address() {
    }

    public Address(AddressType type, String street, City city) {
        this.type = type;
        this.street = street;
        this.city = city;
    }

    public String getId() {
        return id;
    }

    public AddressType getType() {
        return type;
    }

    public String getStreet() {
        return street;
    }

    public City getCity() {
        return city;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }
}
