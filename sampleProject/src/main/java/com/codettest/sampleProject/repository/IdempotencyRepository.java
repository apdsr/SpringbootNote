package com.codettest.sampleProject.repository;

import com.codettest.sampleProject.model.IdempotencyRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/** The key is the primary key, so two rows with the same key cannot exist. */
@Repository
public interface IdempotencyRepository extends JpaRepository<IdempotencyRecord, String> {
}
