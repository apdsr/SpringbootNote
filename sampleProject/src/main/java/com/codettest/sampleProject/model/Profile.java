package com.codettest.sampleProject.model;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;

/**
 * One profile for one user. This side owns user_id, and the column is unique,
 * so a second profile cannot point at the same user.
 *
 * Follow-up questions:
 *
 * Q: Without unique = true, is it still one-to-one?
 * A: Only in Java. The table would allow two profiles for one user. The
 *    constraint is what makes the database enforce it.
 *
 * Q: What does @MapsId do?
 * A: It reuses the user's id as this table's primary key. Then there is no
 *    separate profile id, and the relation can be loaded by primary key.
 */
@Entity
public class Profile {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    private String phone;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", unique = true, nullable = false)
    private User user;

    public Profile() {
    }

    public Profile(String phone) {
        this.phone = phone;
    }

    public String getId() {
        return id;
    }

    public String getPhone() {
        return phone;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }
}
