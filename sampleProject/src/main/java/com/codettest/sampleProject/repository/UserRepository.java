package com.codettest.sampleProject.repository;

import com.codettest.sampleProject.model.User;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Derived queries plus @Query. The method name is enough for And, Or, and
 * EndingWith. @Query is used when the SQL is easier to read than the name.
 *
 * Say this:
 * "JPQL says User and u.userName. Native SQL says app_user and user_name.
 * The table is app_user because user is a reserved word. CONCAT builds the
 * LIKE pattern in JPQL. Writing LIKE %:domain is not valid.
 *
 * Email is not unique, so findByEmail returns a List. Optional would throw
 * IncorrectResultSizeDataAccessException when two rows share an email."
 *
 * Follow-up questions:
 *
 * Q: What is the N+1 problem, and where would it show up here?
 * A: findByUserName loads N users in one query. Reading user.getAddresses()
 *    on each one then runs one more query per user, so N+1 queries. The fix is
 *    a fetch join, "SELECT u FROM User u LEFT JOIN FETCH u.addresses", or
 *    @EntityGraph(attributePaths = "addresses") on the method.
 *
 * Q: Can I JOIN FETCH two collections at once?
 * A: Not with two List fields. Hibernate throws MultipleBagFetchException.
 *    Use Set, or fetch the second collection in a separate query. Even with Set,
 *    two collections multiply into a large result set.
 *
 * Q: Why does a derived delete need a transaction, and where is it?
 * A: deleteBy loads the rows and removes each one. Spring Data makes the
 *    derived delete transactional, and @DataJpaTest wraps each test in one.
 *    A @Modifying @Query needs @Transactional explicitly.
 *
 * Q: How does paging look?
 * A: Page<User> findByUserName(String userName, Pageable pageable). Page also
 *    runs a COUNT query. Slice does not, so it is cheaper for "next page" UIs.
 */
@Repository
public interface UserRepository extends JpaRepository<User, String> {

    List<User> findByUserName(String userName);

    List<User> findByEmail(String email);

    List<User> findByUserNameAndEmail(String userName, String email);

    List<User> findByUserNameOrEmail(String userName, String email);

    List<User> findByEmailEndingWith(String domain);

    List<User> findByUserNameContainingIgnoreCase(String part);

    List<User> findByUserNameOrderByEmailAsc(String userName);

    boolean existsByEmail(String email);

    long countByUserName(String userName);

    /** JPQL. Both named parameters must match. */
    @Query("SELECT u FROM User u WHERE u.userName = :userName AND u.email = :email")
    List<User> findByNameAndEmailJpql(@Param("userName") String userName, @Param("email") String email);

    /** JPQL LIKE. CONCAT('%', :domain) is the ending-with pattern. */
    @Query("SELECT u FROM User u WHERE u.email LIKE CONCAT('%', :domain)")
    List<User> findByEmailDomainJpql(@Param("domain") String domain);

    /** Native SQL. user_name is the column. u.userName would not compile here. */
    @Query(value = "SELECT * FROM app_user WHERE user_name = :userName", nativeQuery = true)
    List<User> findByUserNameNative(@Param("userName") String userName);

    /** Bulk update of one column. The id does not change. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("UPDATE User u SET u.email = :email WHERE u.id = :id")
    int changeEmail(@Param("id") String id, @Param("email") String email);
}
