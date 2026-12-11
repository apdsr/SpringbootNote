package com.codettest.sampleProject.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.codettest.sampleProject.model.Admin;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

/**
 * Repository tests. These are not Mockito tests.
 *
 * @DataJpaTest starts only the JPA slice: a real repository, Hibernate, and an
 * in-memory H2 database. Each test rolls back, so one test cannot see another
 * test's rows. No web server and no AdminService.
 *
 * Use this layer to prove the query, not the business rules.
 * Say in an interview: "I don't mock the repository when I want to check SQL."
 *
 * Follow-up questions:
 *
 * Q: H2 passes. Can Postgres still fail?
 * A: Yes. H2 is not Postgres: types, keywords, and native SQL can differ.
 *    Testcontainers starts a real Postgres for the same test.
 *
 * Q: Why does each test start with an empty table?
 * A: @DataJpaTest is @Transactional, and each test rolls back at the end.
 *
 * Q: The insert is never visible in the log for some tests. Why?
 * A: Without a flush, Hibernate may keep the insert queued and answer
 *    findById from its first-level cache. Call flush and clear to force SQL.
 */
@DataJpaTest
class AdminRepositoryTest {

    @Autowired
    private AdminRepository adminRepository;

    /** save + findById — positive. The row that was inserted is the row that is read. */
    @Test
    void save_thenFindById_returnsTheSameRow() {
        adminRepository.save(new Admin("1", "Abhijit"));

        Admin found = adminRepository.findById("1").orElseThrow();

        assertEquals("1", found.getId());
        assertEquals("Abhijit", found.getName());
    }

    /** findById — negative. A missing id is Optional.empty(), not an exception. */
    @Test
    void findById_isEmptyWhenNothingWasSaved() {
        assertTrue(adminRepository.findById("missing").isEmpty());
    }

    /**
     * findByName — positive, and a filter check.
     * Two rows match the name and one does not. The query must return only the two.
     */
    @Test
    void findByName_returnsOnlyMatchingRows() {
        adminRepository.save(new Admin("1", "Abhijit"));
        adminRepository.save(new Admin("2", "Abhijit"));
        adminRepository.save(new Admin("3", "Sarma"));

        List<Admin> matches = adminRepository.findByName("Abhijit");

        assertEquals(2, matches.size());
        assertTrue(matches.stream().allMatch(admin -> admin.getName().equals("Abhijit")));
    }

    /**
     * save — same id twice.
     * The id is the primary key, so the second save is an update, not a second row.
     * count() == 1 is the assert that proves it.
     */
    @Test
    void save_sameId_updatesTheExistingRow() {
        adminRepository.save(new Admin("1", "Abhijit"));
        adminRepository.save(new Admin("1", "Abhijit Sarma"));

        assertEquals(1, adminRepository.count());
        assertEquals("Abhijit Sarma", adminRepository.findById("1").orElseThrow().getName());
    }

    /** deleteById — the row is gone. findById is empty afterwards. */
    @Test
    void deleteById_removesTheRow() {
        adminRepository.save(new Admin("1", "Abhijit"));

        adminRepository.deleteById("1");

        assertTrue(adminRepository.findById("1").isEmpty());
    }

    /** IgnoreCase — ABHIJIT matches Abhijit. = would not. */
    @Test
    void findByNameIgnoreCase_matchesAnyCase() {
        adminRepository.save(new Admin("1", "Abhijit"));

        assertEquals(1, adminRepository.findByNameIgnoreCase("ABHIJIT").size());
        assertTrue(adminRepository.findByName("ABHIJIT").isEmpty());
    }

    /** Containing — LIKE %hij%. The whole name is not required. */
    @Test
    void findByNameContaining_matchesAPartOfTheName() {
        adminRepository.save(new Admin("1", "Abhijit"));
        adminRepository.save(new Admin("2", "Sarma"));

        List<Admin> matches = adminRepository.findByNameContaining("hij");

        assertEquals(1, matches.size());
        assertEquals("1", matches.get(0).getId());
    }

    /** StartingWith — LIKE Abh%. A match in the middle does not count. */
    @Test
    void findByNameStartingWith_matchesOnlyThePrefix() {
        adminRepository.save(new Admin("1", "Abhijit"));
        adminRepository.save(new Admin("2", "XAbhijit"));

        assertEquals(List.of("1"), adminRepository.findByNameStartingWith("Abh").stream()
                .map(Admin::getId).toList());
    }

    /** OrderBy — both rows match the name. The smaller id comes first. */
    @Test
    void findByNameOrderByIdAsc_sortsTheMatches() {
        adminRepository.save(new Admin("2", "Abhijit"));
        adminRepository.save(new Admin("1", "Abhijit"));

        List<String> ids = adminRepository.findByNameOrderByIdAsc("Abhijit").stream()
                .map(Admin::getId).toList();

        assertEquals(List.of("1", "2"), ids);
    }

    /** existsBy — true or false. The admin object is not loaded. */
    @Test
    void existsByName_isTrueOnlyWhenARowMatches() {
        adminRepository.save(new Admin("1", "Abhijit"));

        assertTrue(adminRepository.existsByName("Abhijit"));
        assertFalse(adminRepository.existsByName("Sarma"));
    }

    /** countBy — the number of rows, not the rows themselves. */
    @Test
    void countByName_returnsHowManyRowsMatch() {
        adminRepository.save(new Admin("1", "Abhijit"));
        adminRepository.save(new Admin("2", "Abhijit"));
        adminRepository.save(new Admin("3", "Sarma"));

        assertEquals(2, adminRepository.countByName("Abhijit"));
    }

    /** deleteBy — the long is the number of deleted rows. The other name stays. */
    @Test
    void deleteByName_removesOnlyMatchingRows() {
        adminRepository.save(new Admin("1", "Abhijit"));
        adminRepository.save(new Admin("2", "Abhijit"));
        adminRepository.save(new Admin("3", "Sarma"));

        assertEquals(2, adminRepository.deleteByName("Abhijit"));
        assertTrue(adminRepository.findById("1").isEmpty());
        assertEquals("Sarma", adminRepository.findById("3").orElseThrow().getName());
    }

    /** @Query JPQL with :name. Sarma is excluded. */
    @Test
    void findByNameJpql_returnsOnlyTheNamedRows() {
        adminRepository.save(new Admin("1", "Abhijit"));
        adminRepository.save(new Admin("2", "Sarma"));

        assertEquals(List.of("1"), adminRepository.findByNameJpql("Abhijit").stream()
                .map(Admin::getId).toList());
    }

    /** @Query JPQL with ?1. The first argument is bound to the first placeholder. */
    @Test
    void findByNamePositional_bindsTheFirstArgument() {
        adminRepository.save(new Admin("1", "Abhijit"));

        assertEquals(1, adminRepository.findByNamePositional("Abhijit").size());
    }

    /** nativeQuery. The SQL names the table admin, not the entity Admin. */
    @Test
    void findByNameNative_usesTheTableName() {
        adminRepository.save(new Admin("1", "Abhijit"));
        adminRepository.save(new Admin("2", "Sarma"));

        assertEquals(List.of("1"), adminRepository.findByNameNative("Abhijit").stream()
                .map(Admin::getId).toList());
    }

    /**
     * @Modifying UPDATE. The returned int is 1. findById sees Sarma because
     * clearAutomatically dropped the cached Admin.
     */
    @Test
    void rename_updatesTheNameInTheDatabase() {
        adminRepository.save(new Admin("1", "Abhijit"));

        assertEquals(1, adminRepository.rename("1", "Sarma"));
        assertEquals("Sarma", adminRepository.findById("1").orElseThrow().getName());
    }
}
