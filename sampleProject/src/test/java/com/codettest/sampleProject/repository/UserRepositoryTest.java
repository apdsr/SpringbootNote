package com.codettest.sampleProject.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.codettest.sampleProject.model.User;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

/**
 * Repository tests. These are not Mockito tests.
 *
 * @DataJpaTest starts Hibernate and H2, not the web layer and not UserService.
 * Each test rolls back. This layer proves findByUserName, not the UUID rule.
 *
 * Follow-up question:
 *
 * Q: Why does the Or test sort the ids before comparing?
 * A: SQL without ORDER BY has no guaranteed order. Asserting a fixed order
 *    would pass on one database and fail on another.
 */
@DataJpaTest
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    /** save + findById — positive. The inserted row is the row that is read. */
    @Test
    void save_thenFindById_returnsTheSameRow() {
        userRepository.save(new User("1", "Abhijit", "abhijit@example.com"));

        User found = userRepository.findById("1").orElseThrow();

        assertEquals("1", found.getId());
        assertEquals("Abhijit", found.getUserName());
        assertEquals("abhijit@example.com", found.getEmail());
    }

    /** findById — negative. A missing id is Optional.empty(), not an exception. */
    @Test
    void findById_isEmptyWhenNothingWasSaved() {
        assertTrue(userRepository.findById("missing").isEmpty());
    }

    /** findByUserName — the query returns only rows with that exact name. */
    @Test
    void findByUserName_returnsOnlyMatchingRows() {
        userRepository.save(new User("1", "Abhijit", "a@example.com"));
        userRepository.save(new User("2", "Abhijit", "b@example.com"));
        userRepository.save(new User("3", "Sarma", "c@example.com"));

        List<User> matches = userRepository.findByUserName("Abhijit");

        assertEquals(2, matches.size());
        assertTrue(matches.stream().allMatch(user -> user.getUserName().equals("Abhijit")));
    }

    /**
     * save — same id twice.
     * The id is the primary key, so the second save updates the row. count() == 1.
     */
    @Test
    void save_sameId_updatesTheExistingRow() {
        userRepository.save(new User("1", "Abhijit", "old@example.com"));
        userRepository.save(new User("1", "Abhijit Sarma", "new@example.com"));

        assertEquals(1, userRepository.count());
        User found = userRepository.findById("1").orElseThrow();
        assertEquals("Abhijit Sarma", found.getUserName());
        assertEquals("new@example.com", found.getEmail());
    }

    /** deleteById — the row is gone. findById is empty afterwards. */
    @Test
    void deleteById_removesTheRow() {
        userRepository.save(new User("1", "Abhijit", "abhijit@example.com"));

        userRepository.deleteById("1");

        assertTrue(userRepository.findById("1").isEmpty());
    }

    /** findByEmail — exact column match. The other address is excluded. */
    @Test
    void findByEmail_returnsOnlyThatAddress() {
        userRepository.save(new User("1", "Abhijit", "a@example.com"));
        userRepository.save(new User("2", "Sarma", "b@example.com"));

        assertEquals(List.of("1"), userRepository.findByEmail("a@example.com").stream()
                .map(User::getId).toList());
    }

    /** And — both columns must match. The same name with another email is out. */
    @Test
    void findByUserNameAndEmail_requiresBoth() {
        userRepository.save(new User("1", "Abhijit", "a@example.com"));
        userRepository.save(new User("2", "Abhijit", "b@example.com"));

        List<User> matches = userRepository.findByUserNameAndEmail("Abhijit", "a@example.com");

        assertEquals(1, matches.size());
        assertEquals("1", matches.get(0).getId());
    }

    /** Or — either column is enough. One row matches the name, the other the email. */
    @Test
    void findByUserNameOrEmail_matchesEitherColumn() {
        userRepository.save(new User("1", "Abhijit", "a@example.com"));
        userRepository.save(new User("2", "Sarma", "b@example.com"));
        userRepository.save(new User("3", "Other", "c@example.com"));

        List<String> ids = userRepository.findByUserNameOrEmail("Abhijit", "b@example.com").stream()
                .map(User::getId).sorted().toList();

        assertEquals(List.of("1", "2"), ids);
    }

    /** EndingWith — LIKE %@example.com. The local part can differ. */
    @Test
    void findByEmailEndingWith_matchesTheDomain() {
        userRepository.save(new User("1", "Abhijit", "a@example.com"));
        userRepository.save(new User("2", "Sarma", "b@other.com"));

        assertEquals(List.of("1"), userRepository.findByEmailEndingWith("@example.com").stream()
                .map(User::getId).toList());
    }

    /** ContainingIgnoreCase — "HIJ" matches "Abhijit". */
    @Test
    void findByUserNameContainingIgnoreCase_ignoresCaseInsideTheName() {
        userRepository.save(new User("1", "Abhijit", "a@example.com"));

        assertEquals(1, userRepository.findByUserNameContainingIgnoreCase("HIJ").size());
    }

    /** OrderByEmailAsc — same name, emails sorted a then b. */
    @Test
    void findByUserNameOrderByEmailAsc_sortsTheMatches() {
        userRepository.save(new User("1", "Abhijit", "b@example.com"));
        userRepository.save(new User("2", "Abhijit", "a@example.com"));

        List<String> emails = userRepository.findByUserNameOrderByEmailAsc("Abhijit").stream()
                .map(User::getEmail).toList();

        assertEquals(List.of("a@example.com", "b@example.com"), emails);
    }

    /** existsByEmail — boolean. A missing address is false, not an exception. */
    @Test
    void existsByEmail_isFalseWhenNothingMatches() {
        userRepository.save(new User("1", "Abhijit", "a@example.com"));

        assertTrue(userRepository.existsByEmail("a@example.com"));
        assertFalse(userRepository.existsByEmail("missing@example.com"));
    }

    /** countByUserName — two rows share the name, so the count is 2. */
    @Test
    void countByUserName_returnsHowManyRowsMatch() {
        userRepository.save(new User("1", "Abhijit", "a@example.com"));
        userRepository.save(new User("2", "Abhijit", "b@example.com"));
        userRepository.save(new User("3", "Sarma", "c@example.com"));

        assertEquals(2, userRepository.countByUserName("Abhijit"));
    }

    /** @Query JPQL. AND is written in the query, not in the method name. */
    @Test
    void findByNameAndEmailJpql_requiresBoth() {
        userRepository.save(new User("1", "Abhijit", "a@example.com"));
        userRepository.save(new User("2", "Abhijit", "b@example.com"));

        assertEquals(List.of("1"),
                userRepository.findByNameAndEmailJpql("Abhijit", "a@example.com").stream()
                        .map(User::getId).toList());
    }

    /** @Query JPQL LIKE. CONCAT adds the leading percent. */
    @Test
    void findByEmailDomainJpql_matchesTheEnding() {
        userRepository.save(new User("1", "Abhijit", "a@example.com"));
        userRepository.save(new User("2", "Sarma", "b@other.com"));

        assertEquals(List.of("1"), userRepository.findByEmailDomainJpql("@example.com").stream()
                .map(User::getId).toList());
    }

    /** nativeQuery. The column is user_name on app_user. */
    @Test
    void findByUserNameNative_usesTheColumnName() {
        userRepository.save(new User("1", "Abhijit", "a@example.com"));
        userRepository.save(new User("2", "Sarma", "b@example.com"));

        assertEquals(List.of("1"), userRepository.findByUserNameNative("Abhijit").stream()
                .map(User::getId).toList());
    }

    /** @Modifying UPDATE. The email changes. The id and the name stay. */
    @Test
    void changeEmail_updatesOnlyTheEmail() {
        userRepository.save(new User("1", "Abhijit", "old@example.com"));

        assertEquals(1, userRepository.changeEmail("1", "new@example.com"));

        User found = userRepository.findById("1").orElseThrow();
        assertEquals("new@example.com", found.getEmail());
        assertEquals("Abhijit", found.getUserName());
    }
}
