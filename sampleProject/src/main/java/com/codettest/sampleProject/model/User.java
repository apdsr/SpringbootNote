package com.codettest.sampleProject.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * One user row. The service assigns the id. The client does not send it.
 *
 * The no-arg constructor is required by JPA.
 * The API does not bind this class from JSON. CreateUserRequest is the request body.
 * employeeCode is not a column. UserResponse builds "EMP" + id when it answers.
 * These associations are not on UserResponse, so they do not leak into JSON.
 * Returning this entity from a controller would also loop: User to Address to User.
 *
 * The table is app_user, not user. USER is a reserved word in H2.
 *
 * Say this about the mappings:
 * "One user has one Profile. Profile owns user_id, so mappedBy on this side
 * means this collection is not a second foreign key.
 * One user has many Address rows. mappedBy = \"user\" points at Address.user,
 * which is the owning side. cascade ALL and orphanRemoval mean saving the
 * user inserts the addresses, and removing an address from this list deletes
 * the row.
 * Many users have many Roles. This side owns the join table user_role.
 * Cascade is PERSIST and MERGE only. REMOVE would delete a shared role when
 * one user is deleted. Fetch is LAZY. EAGER collections are loaded every time,
 * and two of them multiply into a cartesian product.
 * addAddress, setProfile, and addRole set both sides. Setting only one side
 * leaves the in-memory graph wrong for the rest of the transaction."
 *
 * Follow-up questions:
 *
 * Q: Which side is the owning side, and why does it matter?
 * A: The side with @JoinColumn or @JoinTable. Hibernate writes the foreign key
 *    from that side only. Adding an address to user.addresses without setting
 *    address.user would save user_id as null.
 *
 * Q: cascade = REMOVE or orphanRemoval?
 * A: REMOVE deletes the addresses when the user is deleted. orphanRemoval also
 *    deletes an address that is taken out of the list while the user stays.
 *
 * Q: Why Set for roles and List for addresses?
 * A: A List in @ManyToMany is a bag. Removing one role makes Hibernate delete
 *    every join row for the user and insert the rest again. A Set deletes one row.
 *
 * Q: What are the default fetch types?
 * A: @ManyToOne and @OneToOne are EAGER. @OneToMany and @ManyToMany are LAZY.
 *    I set LAZY everywhere and fetch what a query needs with JOIN FETCH.
 *
 * Q: Is the LAZY on profile honoured?
 * A: Not always. This is the inverse side of a one-to-one. Hibernate cannot
 *    know whether to put null or a proxy without querying profile, so it often
 *    loads it anyway. Mapping it from Profile only, or with @MapsId, avoids that.
 *
 * Q: When does LazyInitializationException happen here?
 * A: When addresses or roles are read after the transaction has ended.
 *    open-in-view is false, so that is outside the service call.
 */
@Entity
@Table(name = "app_user")
public class User {

    @Id
    private String id;
    private String userName;
    private String email;

    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private Profile profile;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Address> addresses = new ArrayList<>();

    @ManyToMany(cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    @JoinTable(
            name = "user_role",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    private Set<Role> roles = new HashSet<>();

    public User() {
    }

    public User(String id, String userName, String email) {
        this.id = id;
        this.userName = userName;
        this.email = email;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Profile getProfile() {
        return profile;
    }

    /** Both sides. Profile.user is the foreign key Hibernate writes. */
    public void setProfile(Profile profile) {
        this.profile = profile;
        if (profile != null) {
            profile.setUser(this);
        }
    }

    public List<Address> getAddresses() {
        return addresses;
    }

    /** Both sides. Address.user is the foreign key. */
    public void addAddress(Address address) {
        addresses.add(address);
        address.setUser(this);
    }

    public Set<Role> getRoles() {
        return roles;
    }

    /** Both sides. User.roles owns the join table. */
    public void addRole(Role role) {
        roles.add(role);
        role.getUsers().add(this);
    }
}
