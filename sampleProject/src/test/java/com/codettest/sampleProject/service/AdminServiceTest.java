package com.codettest.sampleProject.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.codettest.sampleProject.exception.AdminNotFoundException;
import com.codettest.sampleProject.exception.InvalidAdminException;
import com.codettest.sampleProject.model.Admin;
import com.codettest.sampleProject.repository.AdminRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for AdminService. No Spring context and no database.
 *
 * Mockito replaces AdminRepository. The service is the real class.
 * @Mock creates the fake repository.
 * @InjectMocks creates AdminService and passes that fake into the constructor.
 *
 * For one method, say which case you are covering:
 * positive (valid input, expected result),
 * negative (bad input or missing data, expected exception),
 * boundary (blank, null, empty list),
 * and interaction (the repository was called, or was not called).
 *
 * Arrange: build the input and stub the mock with when(...).thenReturn(...).
 * Act: call the real service method.
 * Assert: check the return value, the exception, or verify(...) the mock.
 *
 * Follow-up questions:
 *
 * Q: @Mock or @MockitoBean?
 * A: @Mock is plain Mockito with no Spring context, as here. @MockitoBean puts
 *    a mock into a Spring context, as in AdminControllerTest. It replaced
 *    @MockBean, which is deprecated since Boot 3.4.
 *
 * Q: when().thenReturn() or doReturn().when()?
 * A: Use doReturn or doThrow for void methods, such as delete, and for spies,
 *    where when() would call the real method.
 *
 * Q: A stub is never used. What happens?
 * A: MockitoExtension uses strict stubs and fails the test with
 *    UnnecessaryStubbingException. That catches a test that no longer tests
 *    what it says.
 *
 * Q: How do I check the argument the service passed?
 * A: ArgumentCaptor. Capture the Admin given to save and assert its fields.
 */
@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock
    private AdminRepository adminRepository;

    @InjectMocks
    private AdminService adminService;

    /**
     * save — positive.
     * A valid admin is passed to the repository and the same object comes back.
     * assertSame checks it is that object, not just an equal copy.
     * verify checks the interaction: save was called once with that admin.
     */
    @Test
    void save_persistsAndReturnsTheAdmin() {
        Admin admin = new Admin("1", "Abhijit");
        when(adminRepository.save(admin)).thenReturn(admin);

        Admin saved = adminService.save(admin);

        assertSame(admin, saved);
        verify(adminRepository).save(admin);
    }

    /**
     * save — negative and boundary.
     * A blank id is invalid. The method must throw before it touches the database.
     * never() is the important assert: a failed validation must not call save.
     */
    @Test
    void save_rejectsBlankIdAndDoesNotCallTheRepository() {
        Admin admin = new Admin("  ", "Abhijit");

        assertThrows(InvalidAdminException.class, () -> adminService.save(admin));
        verify(adminRepository, never()).save(admin);
    }

    /** save — boundary. null name is the same validation failure as a blank name. */
    @Test
    void save_rejectsNullName() {
        Admin admin = new Admin("1", null);

        assertThrows(InvalidAdminException.class, () -> adminService.save(admin));
        verify(adminRepository, never()).save(admin);
    }

    /** save — negative. A null argument must not cause a NullPointerException. */
    @Test
    void save_rejectsNullAdmin() {
        assertThrows(InvalidAdminException.class, () -> adminService.save(null));
        verify(adminRepository, never()).save(null);
    }

    /**
     * getById — positive.
     * The repository returns Optional.of(admin). The service unwraps it.
     * Stub findById, because the real database is not here.
     */
    @Test
    void getById_returnsTheStoredAdmin() {
        Admin admin = new Admin("1", "Abhijit");
        when(adminRepository.findById("1")).thenReturn(Optional.of(admin));

        assertEquals("Abhijit", adminService.getById("1").getName());
    }

    /**
     * getById — negative.
     * Optional.empty() means the row does not exist.
     * Assert the exception type and the message, so a wrong id is not swallowed.
     */
    @Test
    void getById_throwsWhenTheIdIsMissing() {
        when(adminRepository.findById("99")).thenReturn(Optional.empty());

        AdminNotFoundException ex = assertThrows(AdminNotFoundException.class,
                () -> adminService.getById("99"));
        assertEquals("Admin not found: 99", ex.getMessage());
    }

    /**
     * findByName — positive.
     * This method only forwards the call. Assert that the list from the
     * repository is the list the service returns.
     */
    @Test
    void findByName_returnsTheRepositoryResult() {
        List<Admin> matches = List.of(new Admin("1", "Abhijit"));
        when(adminRepository.findByName("Abhijit")).thenReturn(matches);

        assertEquals(matches, adminService.findByName("Abhijit"));
    }

    /** findByName — boundary. No match is an empty list, not null and not an exception. */
    @Test
    void findByName_returnsEmptyListWhenNothingMatches() {
        when(adminRepository.findByName("nobody")).thenReturn(List.of());

        assertEquals(List.of(), adminService.findByName("nobody"));
    }

    /** replace — positive. The id stays. The name is the new one. */
    @Test
    void replace_updatesTheNameOfAnExistingAdmin() {
        Admin admin = new Admin("1", "Old");
        when(adminRepository.findById("1")).thenReturn(Optional.of(admin));
        when(adminRepository.save(admin)).thenReturn(admin);

        assertEquals("New", adminService.replace("1", "New").getName());
        assertEquals("1", admin.getId());
    }

    /** replace — negative. A missing id is 404 from getById, and save is not called. */
    @Test
    void replace_throwsWhenTheIdIsMissing() {
        when(adminRepository.findById("99")).thenReturn(Optional.empty());

        assertThrows(AdminNotFoundException.class, () -> adminService.replace("99", "New"));
        verify(adminRepository, never()).save(any());
    }

    /** replace — boundary. A blank name is invalid even when the row exists. */
    @Test
    void replace_rejectsBlankName() {
        assertThrows(InvalidAdminException.class, () -> adminService.replace("1", "  "));
        verify(adminRepository, never()).findById(any());
    }

    /** patch — positive. Only the sent field changes. */
    @Test
    void patch_updatesTheName() {
        Admin admin = new Admin("1", "Old");
        when(adminRepository.findById("1")).thenReturn(Optional.of(admin));
        when(adminRepository.save(admin)).thenReturn(admin);

        assertEquals("New", adminService.patch("1", "New").getName());
    }

    /** patch — boundary. Null means the field was omitted, so the row is not saved. */
    @Test
    void patch_withNoName_doesNotSave() {
        Admin admin = new Admin("1", "Old");
        when(adminRepository.findById("1")).thenReturn(Optional.of(admin));

        assertEquals("Old", adminService.patch("1", null).getName());
        verify(adminRepository, never()).save(any());
    }

    /** patch — negative. A present but blank name is rejected. */
    @Test
    void patch_rejectsBlankName() {
        Admin admin = new Admin("1", "Old");
        when(adminRepository.findById("1")).thenReturn(Optional.of(admin));

        assertThrows(InvalidAdminException.class, () -> adminService.patch("1", "  "));
        verify(adminRepository, never()).save(any());
    }

    /** delete — positive. The row exists, so deleteById runs. */
    @Test
    void delete_removesAnExistingAdmin() {
        when(adminRepository.existsById("1")).thenReturn(true);

        adminService.delete("1");

        verify(adminRepository).deleteById("1");
    }

    /** delete — negative. A missing id must not look like a successful delete. */
    @Test
    void delete_throwsWhenTheIdIsMissing() {
        when(adminRepository.existsById("99")).thenReturn(false);

        assertThrows(AdminNotFoundException.class, () -> adminService.delete("99"));
        verify(adminRepository, never()).deleteById(any());
    }
}
