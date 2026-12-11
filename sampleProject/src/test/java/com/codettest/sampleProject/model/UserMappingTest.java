package com.codettest.sampleProject.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.codettest.sampleProject.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

/**
 * Proves the mappings, not the HTTP rules.
 * clear() drops the persistence cache so the next find reads the database.
 *
 * Follow-up questions:
 *
 * Q: Why flush and clear before the assertions?
 * A: Without them findById returns the same Java object that was saved, from
 *    the first-level cache. The test would pass even if nothing was written.
 *
 * Q: What is the first-level cache?
 * A: The persistence context. One per transaction. The same id returns the
 *    same instance, and changes to it are written at flush by dirty checking.
 *
 * Q: Why persist in the shared-role test instead of repository.save?
 * A: The ids are set, so save would call merge. Merge follows Role.users and
 *    tries to load the second user before it exists.
 */
@DataJpaTest
class UserMappingTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TestEntityManager entityManager;

    /** Cascade from the user inserts the profile, the addresses, and the role. */
    @Test
    void save_cascadesProfileAddressesAndRole() {
        User user = new User("1", "Abhijit", "a@example.com");
        user.setProfile(new Profile("99999"));
        user.addAddress(new Address(AddressType.HOME, "12 MG Road", new City("Pune", "411001")));
        user.addAddress(new Address(AddressType.WORK, "1 Tower", new City("Mumbai", "400001")));
        user.addRole(new Role("ADMIN"));
        userRepository.save(user);
        entityManager.flush();
        entityManager.clear();

        User found = userRepository.findById("1").orElseThrow();

        assertEquals("99999", found.getProfile().getPhone());
        assertEquals(2, found.getAddresses().size());
        assertTrue(found.getAddresses().stream()
                .anyMatch(address -> "Pune".equals(address.getCity().getCityName())));
        assertEquals(1, found.getRoles().size());
        assertEquals("ADMIN", found.getRoles().iterator().next().getName());
    }

    /** orphanRemoval. Taking the address off the list deletes the row. */
    @Test
    void removingAnAddress_deletesTheRow() {
        User user = new User("1", "Abhijit", "a@example.com");
        user.addAddress(new Address(AddressType.HOME, "12 MG Road", new City("Pune", "411001")));
        user.addAddress(new Address(AddressType.WORK, "1 Tower", new City("Mumbai", "400001")));
        userRepository.save(user);
        entityManager.flush();
        entityManager.clear();

        User found = userRepository.findById("1").orElseThrow();
        found.getAddresses().removeIf(address -> address.getType() == AddressType.WORK);
        entityManager.flush();
        entityManager.clear();

        User reloaded = userRepository.findById("1").orElseThrow();
        assertEquals(1, reloaded.getAddresses().size());
        assertEquals(AddressType.HOME, reloaded.getAddresses().get(0).getType());
    }

    /**
     * The role is shared. Deleting the user removes the join row, not the role.
     * CascadeType.REMOVE is not on the many-to-many.
     */
    @Test
    void deleteUser_keepsTheSharedRole() {
        Role admin = new Role("ADMIN");
        User first = new User("1", "Abhijit", "a@example.com");
        User second = new User("2", "Sarma", "b@example.com");
        first.addRole(admin);
        second.addRole(admin);
        // persist, not repository.save. User.id is already set, so save() merges.
        // Merge walks Role.users and tries to load user 2 before that insert.
        entityManager.persist(first);
        entityManager.persist(second);
        entityManager.flush();

        userRepository.deleteById("1");
        entityManager.flush();
        entityManager.clear();

        assertTrue(userRepository.findById("1").isEmpty());
        User remaining = userRepository.findById("2").orElseThrow();
        assertEquals("ADMIN", remaining.getRoles().iterator().next().getName());
    }
}
