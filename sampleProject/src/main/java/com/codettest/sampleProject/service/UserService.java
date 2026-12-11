package com.codettest.sampleProject.service;

import com.codettest.sampleProject.exception.InvalidUserException;
import com.codettest.sampleProject.exception.UserNotFoundException;
import com.codettest.sampleProject.model.User;
import com.codettest.sampleProject.repository.UserRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Business rules for users. The controller calls this. This calls the repository.
 *
 * Say this:
 * "The client does not choose the id. save assigns a UUID when the id is blank,
 * then the repository inserts the row. Admin is the other way: the client sends
 * the id, and saving the same id again updates that row.
 *
 * I check null and blank here as well as in @Valid. A listener or another
 * service can call save without going through the controller.
 * getById throws when the row is missing. findByUserName returns an empty list.
 *
 * replace is PUT: both fields are required and the id does not change.
 * patch is PATCH: null means omitted. A blank value is rejected.
 * delete checks that the row exists first. deleteById alone would succeed
 * when nothing was deleted."
 *
 * Follow-up questions:
 *
 * Q: Why assign the UUID here instead of @GeneratedValue on User?
 * A: Either works. There is a cost to doing it here. Spring Data's save calls
 *    persist when the id is null and merge when it is not. The id is set before
 *    save, so merge runs a SELECT first to see if the row exists. @GeneratedValue,
 *    as Address uses, or implementing Persistable to report isNew, avoids that.
 *
 * Q: patch treats null as "not sent". How does a client clear a field?
 * A: With a record it cannot. JSON null and a missing key both become null.
 *    JSON Merge Patch (RFC 7396), or a JsonNullable or Optional field, can tell
 *    the two apart.
 *
 * Q: Same @Transactional gap as AdminService?
 * A: Yes. replace and patch read then write in two transactions. Put
 *    @Transactional on them and add @Version so a concurrent change fails
 *    with OptimisticLockException instead of being overwritten.
 *
 * Q: Two users sign up with the same email at the same moment. What stops it?
 * A: Nothing here. An existsByEmail check is not enough, because both requests
 *    can pass it before either inserts. A unique constraint on the column is
 *    the real guard. The second insert fails with DataIntegrityViolationException,
 *    which the handler would map to 409 Conflict.
 */
@Service
public class UserService {

    private final UserRepository userRepository;

    @Autowired
    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public User save(User user) {
        if (user == null) {
            throw new InvalidUserException();
        }
        if (isBlank(user.getUserName()) || isBlank(user.getEmail())) {
            throw new InvalidUserException();
        }
        if (isBlank(user.getId())) {
            user.setId(UUID.randomUUID().toString());
        }
        return userRepository.save(user);
    }

    public User getById(String id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id));
    }

    public List<User> findByUserName(String userName) {
        return userRepository.findByUserName(userName);
    }

    public User replace(String id, String userName, String email) {
        if (isBlank(userName) || isBlank(email)) {
            throw new InvalidUserException();
        }
        User user = getById(id);
        user.setUserName(userName);
        user.setEmail(email);
        return userRepository.save(user);
    }

    public User patch(String id, String userName, String email) {
        User user = getById(id);
        boolean changed = false;
        if (userName != null) {
            if (isBlank(userName)) {
                throw new InvalidUserException();
            }
            user.setUserName(userName);
            changed = true;
        }
        if (email != null) {
            if (isBlank(email)) {
                throw new InvalidUserException();
            }
            user.setEmail(email);
            changed = true;
        }
        return changed ? userRepository.save(user) : user;
    }

    public void delete(String id) {
        if (!userRepository.existsById(id)) {
            throw new UserNotFoundException(id);
        }
        userRepository.deleteById(id);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
