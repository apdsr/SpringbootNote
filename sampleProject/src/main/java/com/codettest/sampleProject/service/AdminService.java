package com.codettest.sampleProject.service;

import com.codettest.sampleProject.exception.AdminNotFoundException;
import com.codettest.sampleProject.exception.InvalidAdminException;
import com.codettest.sampleProject.model.Admin;
import com.codettest.sampleProject.repository.AdminRepository;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Business rules for admins. The controller calls this. This calls the repository.
 *
 * save: reject null, blank id, or blank name. Otherwise save.
 *       The same id again updates that row, because the id is the primary key.
 * getById: return the row, or throw AdminNotFoundException when it is missing.
 * findByName: pass the call through. An unknown name is an empty list.
 * replace: PUT. The row must exist. name replaces the old name. The id does not change.
 * patch: a null name is omitted and the row is not saved. A blank name is rejected.
 * delete:  the row must exist. deleteById on a missing id would delete nothing and look like success.
 *
 * Follow-up questions:
 *
 * Q: The controller already uses @Valid. Why check again here?
 * A: The service is the business boundary. A Kafka listener, a scheduler, or
 *    another service can call save without HTTP. @Valid only runs in MVC.
 *
 * Q: There is no @Transactional here. Is that a problem?
 * A: Each repository call runs in its own transaction, because the Spring
 *    Data implementation is transactional. replace and patch call findById
 *    and then save, so that is two transactions. Another request can change
 *    the row between them, and its change is lost. The fix is @Transactional
 *    on the method so read and write share one transaction, plus a @Version
 *    field for optimistic locking. With @Transactional the save call is not
 *    even needed: dirty checking writes the change at commit.
 *
 * Q: Does deleteById throw when the id is missing?
 * A: Not in Spring Data JPA 3. It did in 2.x with EmptyResultDataAccessException.
 *    Now it silently deletes nothing, so delete checks existsById first.
 *
 * Q: Why are the exceptions unchecked?
 * A: Callers are not forced to catch what they cannot fix, and @Transactional
 *    rolls back on RuntimeException by default. A checked exception does not
 *    roll back unless rollbackFor says so.
 *
 * Q: save or saveAndFlush?
 * A: save queues the SQL until the transaction flushes or commits.
 *    saveAndFlush sends it now, which is useful to hit a constraint violation
 *    inside the method instead of at commit.
 */
@Service
public class AdminService {

    private final AdminRepository adminRepository;

    /** One constructor, so Spring injects the repository. @Autowired makes that obvious. */
    @Autowired
    public AdminService(AdminRepository adminRepository) {
        this.adminRepository = adminRepository;
    }

    public Admin save(Admin admin) {
        // Check null first. Reading getId() on a null admin would be a NullPointerException.
        if (admin == null) {
            throw new InvalidAdminException();
        }
        if (isBlank(admin.getId()) || isBlank(admin.getName())) {
            throw new InvalidAdminException();
        }
        return adminRepository.save(admin);
    }

    public Admin getById(String id) {
        return adminRepository.findById(id)
                .orElseThrow(() -> new AdminNotFoundException(id));
    }

    public List<Admin> findByName(String name) {
        return adminRepository.findByName(name);
    }

    public Admin replace(String id, String name) {
        if (isBlank(name)) {
            throw new InvalidAdminException();
        }
        Admin admin = getById(id);
        admin.setName(name);
        return adminRepository.save(admin);
    }

    public Admin patch(String id, String name) {
        Admin admin = getById(id);
        if (name == null) {
            return admin;
        }
        if (isBlank(name)) {
            throw new InvalidAdminException();
        }
        admin.setName(name);
        return adminRepository.save(admin);
    }

    public void delete(String id) {
        if (!adminRepository.existsById(id)) {
            throw new AdminNotFoundException(id);
        }
        adminRepository.deleteById(id);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
