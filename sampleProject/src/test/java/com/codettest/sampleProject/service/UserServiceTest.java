package com.codettest.sampleProject.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.codettest.sampleProject.exception.InvalidUserException;
import com.codettest.sampleProject.exception.UserNotFoundException;
import com.codettest.sampleProject.model.User;
import com.codettest.sampleProject.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for UserService. No Spring context and no database.
 *
 * positive: a valid user is saved, and a blank id becomes a UUID.
 * negative: a missing id throws UserNotFoundException.
 * boundary: null user, blank userName, null email, empty search.
 * interaction: a rejected save never calls the repository.
 *
 * Follow-up question:
 *
 * Q: Why thenAnswer instead of thenReturn in the UUID test?
 * A: The id is created inside the service, so the test cannot build the
 *    expected object in advance. thenAnswer returns the argument that was passed.
 */
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserService userService;

    /**
     * save — positive.
     * The controller passes a null id. The service must fill one before save.
     * thenAnswer returns the same instance, so the assigned id is visible.
     */
    @Test
    void save_assignsAnIdWhenTheClientDidNotSendOne() {
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User saved = userService.save(new User(null, "Abhijit", "abhijit@example.com"));

        assertFalse(saved.getId() == null || saved.getId().isBlank());
        assertEquals("Abhijit", saved.getUserName());
        verify(userRepository).save(saved);
    }

    /** save — positive. An id that was already set is kept. The same id updates that row. */
    @Test
    void save_keepsAnIdThatWasAlreadySet() {
        User user = new User("1", "Abhijit", "abhijit@example.com");
        when(userRepository.save(user)).thenReturn(user);

        assertEquals("1", userService.save(user).getId());
    }

    /** save — negative and boundary. A blank name must not reach the database. */
    @Test
    void save_rejectsBlankUserNameAndDoesNotCallTheRepository() {
        User user = new User(null, "  ", "abhijit@example.com");

        assertThrows(InvalidUserException.class, () -> userService.save(user));
        verify(userRepository, never()).save(any());
    }

    /** save — boundary. null email is the same failure as a blank email. */
    @Test
    void save_rejectsNullEmail() {
        User user = new User("1", "Abhijit", null);

        assertThrows(InvalidUserException.class, () -> userService.save(user));
        verify(userRepository, never()).save(any());
    }

    /** save — negative. A null argument must not cause a NullPointerException. */
    @Test
    void save_rejectsNullUser() {
        assertThrows(InvalidUserException.class, () -> userService.save(null));
        verify(userRepository, never()).save(any());
    }

    /** getById — positive. Optional.of is unwrapped to the row. */
    @Test
    void getById_returnsTheStoredUser() {
        User user = new User("1", "Abhijit", "abhijit@example.com");
        when(userRepository.findById("1")).thenReturn(Optional.of(user));

        assertEquals("Abhijit", userService.getById("1").getUserName());
    }

    /** getById — negative. Optional.empty() becomes UserNotFoundException with the id. */
    @Test
    void getById_throwsWhenTheIdIsMissing() {
        when(userRepository.findById("99")).thenReturn(Optional.empty());

        UserNotFoundException ex = assertThrows(UserNotFoundException.class,
                () -> userService.getById("99"));
        assertEquals("User not found: 99", ex.getMessage());
    }

    /** findByUserName — positive. The service returns the repository list unchanged. */
    @Test
    void findByUserName_returnsTheRepositoryResult() {
        List<User> matches = List.of(new User("1", "Abhijit", "abhijit@example.com"));
        when(userRepository.findByUserName("Abhijit")).thenReturn(matches);

        assertEquals(matches, userService.findByUserName("Abhijit"));
    }

    /** findByUserName — boundary. No match is an empty list, not null and not an exception. */
    @Test
    void findByUserName_returnsEmptyListWhenNothingMatches() {
        when(userRepository.findByUserName("nobody")).thenReturn(List.of());

        assertEquals(List.of(), userService.findByUserName("nobody"));
    }

    /** replace — positive. Both fields change. The id does not. */
    @Test
    void replace_updatesNameAndEmailAndKeepsTheId() {
        User user = new User("1", "Old", "old@example.com");
        when(userRepository.findById("1")).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);

        User updated = userService.replace("1", "New", "new@example.com");

        assertEquals("1", updated.getId());
        assertEquals("New", updated.getUserName());
        assertEquals("new@example.com", updated.getEmail());
    }

    /** replace — negative. Missing id does not save. */
    @Test
    void replace_throwsWhenTheIdIsMissing() {
        when(userRepository.findById("99")).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class,
                () -> userService.replace("99", "New", "new@example.com"));
        verify(userRepository, never()).save(any());
    }

    /** patch — positive. Only the email was sent, so the name stays. */
    @Test
    void patch_changesOnlyTheEmail() {
        User user = new User("1", "Abhijit", "old@example.com");
        when(userRepository.findById("1")).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);

        User updated = userService.patch("1", null, "new@example.com");

        assertEquals("Abhijit", updated.getUserName());
        assertEquals("new@example.com", updated.getEmail());
    }

    /** patch — boundary. Both fields omitted means no save. */
    @Test
    void patch_withNothing_doesNotSave() {
        User user = new User("1", "Abhijit", "old@example.com");
        when(userRepository.findById("1")).thenReturn(Optional.of(user));

        userService.patch("1", null, null);

        verify(userRepository, never()).save(any());
    }

    /** patch — negative. A blank name that was actually sent is rejected. */
    @Test
    void patch_rejectsBlankUserName() {
        User user = new User("1", "Abhijit", "old@example.com");
        when(userRepository.findById("1")).thenReturn(Optional.of(user));

        assertThrows(InvalidUserException.class, () -> userService.patch("1", "  ", null));
        verify(userRepository, never()).save(any());
    }

    /** delete — positive. */
    @Test
    void delete_removesAnExistingUser() {
        when(userRepository.existsById("1")).thenReturn(true);

        userService.delete("1");

        verify(userRepository).deleteById("1");
    }

    /** delete — negative. Missing id does not call deleteById. */
    @Test
    void delete_throwsWhenTheIdIsMissing() {
        when(userRepository.existsById("99")).thenReturn(false);

        assertThrows(UserNotFoundException.class, () -> userService.delete("99"));
        verify(userRepository, never()).deleteById(any());
    }
}
