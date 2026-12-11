package com.codettest.sampleProject.repository;

import com.codettest.sampleProject.model.Admin;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Two ways to write a query. The findBy methods are derived. The @Query
 * methods are written by hand.
 *
 * Say this:
 * "findBy is the subject. The property after By is a column.
 * IgnoreCase, Containing, StartingWith, OrderBy, existsBy, countBy, and
 * deleteBy are keywords Spring Data turns into SQL. A wrong property name
 * fails at startup.
 *
 * @Query is for a query the method name cannot say. JPQL uses the entity
 * and the field: Admin and a.name. Native SQL uses the table and the column:
 * admin and name. nativeQuery = true is the switch. :name is a named
 * parameter. ?1 is positional. I prefer :name because swapping two arguments
 * cannot silently bind the wrong value.
 *
 * UPDATE and DELETE through @Query need @Modifying. clearAutomatically drops
 * the cached entity, or the next findById returns the old name.
 * flushAutomatically writes the pending insert first, or the UPDATE runs
 * before the INSERT and changes zero rows."
 *
 * Follow-up questions:
 *
 * Q: Derived, JPQL, or native: how do I choose?
 * A: Derived for one or two simple conditions. JPQL when the name gets long,
 *    or for a join, GROUP BY, or a constructor projection. Native only for
 *    database features JPQL lacks, such as a window function or a JSON column.
 *    Native SQL is tied to one database and is not checked against the entities.
 *
 * Q: When is a broken query detected?
 * A: Derived and JPQL queries are parsed at startup, so a typo stops the app.
 *    Native SQL is sent as written. A typo there fails on the first call.
 *
 * Q: Is @Repository needed on a Spring Data interface?
 * A: No. Spring Data creates the proxy either way, and exception translation
 *    is applied to the proxy. It is here to make the layer obvious.
 *
 * Q: CrudRepository, PagingAndSortingRepository, or JpaRepository?
 * A: JpaRepository extends both and adds flush, saveAndFlush, and batch
 *    deletes. It returns List instead of Iterable.
 *
 * Q: What does @Modifying return, and why int?
 * A: The update count from JDBC. 0 means the WHERE matched nothing, which the
 *    caller can treat as not found.
 *
 * Q: How do I return only some columns?
 * A: A projection. An interface with getName() as the return type, or a DTO
 *    record with "SELECT new ...Dto(a.id, a.name)". Hibernate then selects
 *    only those columns.
 */
@Repository
public interface AdminRepository extends JpaRepository<Admin, String> {

    List<Admin> findByName(String name);

    List<Admin> findByNameIgnoreCase(String name);

    List<Admin> findByNameContaining(String part);

    List<Admin> findByNameStartingWith(String prefix);

    List<Admin> findByNameOrderByIdAsc(String name);

    boolean existsByName(String name);

    long countByName(String name);

    long deleteByName(String name);

    /** JPQL. The name Admin is the entity. a.name is the field, not the column. */
    @Query("SELECT a FROM Admin a WHERE a.name = :name")
    List<Admin> findByNameJpql(@Param("name") String name);

    /** Same filter with a positional parameter. ?1 is the first argument. */
    @Query("SELECT a FROM Admin a WHERE a.name = ?1")
    List<Admin> findByNamePositional(String name);

    /** Native SQL. The table is admin. A renamed column breaks this, not JPQL. */
    @Query(value = "SELECT * FROM admin WHERE name = :name", nativeQuery = true)
    List<Admin> findByNameNative(@Param("name") String name);

    /**
     * Bulk update. The int is the number of rows changed.
     * @Transactional is required. A read-only transaction would reject it.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("UPDATE Admin a SET a.name = :name WHERE a.id = :id")
    int rename(@Param("id") String id, @Param("name") String name);
}
