package com.codettest.sampleProject.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.codettest.sampleProject.exception.IdempotencyConflictException;
import com.codettest.sampleProject.exception.InvalidUserException;
import com.codettest.sampleProject.exception.UserNotFoundException;
import com.codettest.sampleProject.model.User;
import com.codettest.sampleProject.service.IdempotencyService;
import com.codettest.sampleProject.service.IdempotentResult;
import com.codettest.sampleProject.service.UserService;
import java.util.function.Supplier;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Interview: slice test of the user HTTP contract.
 *
 * Say this:
 * "@WebMvcTest loads the controller, Jackson, validation, and the advice.
 * It does not start JPA. @MockitoBean replaces UserService. any(User.class)
 * is required on save because the controller does new User(...), so a specific
 * instance would not match.
 *
 * Search is a list. No row is [], not the word null. A missing id is 404."
 *
 * Follow-up question:
 *
 * Q: Why doThrow for delete instead of when().thenThrow()?
 * A: delete returns void. when() needs a return value to wrap, so void
 *    methods are stubbed with doThrow(...).when(mock).delete(id).
 */
@WebMvcTest(UserController.class)
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private IdempotencyService idempotencyService;

    /** Both names are joined, then the service is asked for that display name. */
    @Test
    void find_withFirstAndLastName_returnsMatchingUsers() throws Exception {
        when(userService.findByUserName("Abhijit Sarma"))
                .thenReturn(List.of(new User("1", "Abhijit Sarma", "abhijit@example.com")));

        mockMvc.perform(get("/api/users")
                        .param("firstName", "Abhijit")
                        .param("lastName", "Sarma"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userName").value("Abhijit Sarma"))
                .andExpect(jsonPath("$[0].employeeCode").value("EMP1"));
    }

    /** lastName is optional. The search name is the first name alone. */
    @Test
    void find_withoutLastName_searchesByFirstNameOnly() throws Exception {
        when(userService.findByUserName("Abhijit")).thenReturn(List.of());

        mockMvc.perform(get("/api/users")
                        .param("firstName", "Abhijit"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    /** The parameter is absent. Spring rejects it before the method runs. */
    @Test
    void find_withoutFirstName_returns400() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isBadRequest());

        verify(userService, never()).findByUserName(any());
    }

    /**
     * firstName= is present but blank. required = true would allow it.
     * @NotBlank on the parameter, enabled by @Validated, returns 400.
     */
    @Test
    void find_withBlankFirstName_returns400() throws Exception {
        mockMvc.perform(get("/api/users").param("firstName", "  "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"))
                .andExpect(jsonPath("$.errors[0].message").value("firstName is required"));

        verify(userService, never()).findByUserName(any());
    }

    /** The stored id is the path id. employeeCode is EMP plus that id. */
    @Test
    void get_returnsTheStoredUser() throws Exception {
        when(userService.getById("101"))
                .thenReturn(new User("101", "Abhijit", "abhijit@example.com"));

        mockMvc.perform(get("/api/users/{id}", "101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("101"))
                .andExpect(jsonPath("$.employeeCode").value("EMP101"))
                .andExpect(jsonPath("$.email").value("abhijit@example.com"));
    }

    /** The service throws. The advice writes 404 ProblemDetail. */
    @Test
    void get_returns404WhenTheUserDoesNotExist() throws Exception {
        when(userService.getById("99")).thenThrow(new UserNotFoundException("99"));

        mockMvc.perform(get("/api/users/{id}", "99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("User not found"))
                .andExpect(jsonPath("$.detail").value("User not found: 99"));
    }

    /** The service's id is the Location, not the user name. */
    @Test
    void create_returns201AndLocation() throws Exception {
        when(userService.save(any(User.class)))
                .thenReturn(new User("1", "Abhijit", "abhijit@example.com"));
        when(idempotencyService.fingerprint(any(), any(), any())).thenReturn("fp");
        when(idempotencyService.run(any(), any(), any())).thenAnswer(invocation -> {
            Supplier<IdempotentResult> work = invocation.getArgument(2);
            return work.get();
        });

        String body = """
                {"userName":"Abhijit","email":"abhijit@example.com"}
                """;

        mockMvc.perform(post("/api/users")
                        .header("Idempotency-Key", "create-user-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/users/1"))
                .andExpect(jsonPath("$.id").value("1"))
                .andExpect(jsonPath("$.userName").value("Abhijit"))
                .andExpect(jsonPath("$.email").value("abhijit@example.com"));
    }

    /** @Email fails before the method. The service is not called. */
    @Test
    void create_withInvalidEmail_returns400() throws Exception {
        String body = """
                {"userName":"Abhijit","email":"not-an-email"}
                """;

        mockMvc.perform(post("/api/users")
                        .header("Idempotency-Key", "create-user-bad-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"))
                .andExpect(jsonPath("$.errors[?(@.field == 'email')].message").value("email is invalid"));

        verify(userService, never()).save(any());
    }

    /** Same key replays the first user. A second save would mint another id. */
    @Test
    void create_replaysTheStoredResponseForTheSameKey() throws Exception {
        when(idempotencyService.fingerprint(any(), any(), any())).thenReturn("fp");
        when(idempotencyService.run(any(), any(), any())).thenReturn(new IdempotentResult(
                201, "http://localhost/api/users/1",
                "{\"id\":\"1\",\"employeeCode\":\"EMP1\",\"userName\":\"Abhijit\",\"email\":\"abhijit@example.com\"}"));

        mockMvc.perform(post("/api/users")
                        .header("Idempotency-Key", "create-user-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userName\":\"Abhijit\",\"email\":\"abhijit@example.com\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/users/1"))
                .andExpect(jsonPath("$.id").value("1"));

        verify(userService, never()).save(any());
    }

    /** Same key, different email. 409, and no second user is created. */
    @Test
    void create_returns409WhenTheKeyIsReusedForADifferentBody() throws Exception {
        when(idempotencyService.fingerprint(any(), any(), any())).thenReturn("other");
        when(idempotencyService.run(any(), any(), any())).thenThrow(new IdempotencyConflictException());

        mockMvc.perform(post("/api/users")
                        .header("Idempotency-Key", "create-user-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userName\":\"Abhijit\",\"email\":\"other@example.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Idempotency conflict"));

        verify(userService, never()).save(any());
    }

    @Test
    void create_returns400WhenTheIdempotencyKeyIsMissing() throws Exception {
        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userName\":\"Abhijit\",\"email\":\"abhijit@example.com\"}"))
                .andExpect(status().isBadRequest());

        verify(userService, never()).save(any());
    }

    /** PUT — positive. The path id stays. Both fields come from the body. */
    @Test
    void replace_returnsTheUpdatedUser() throws Exception {
        when(userService.replace("1", "Sarma", "sarma@example.com"))
                .thenReturn(new User("1", "Sarma", "sarma@example.com"));

        mockMvc.perform(put("/api/users/{id}", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userName\":\"Sarma\",\"email\":\"sarma@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("1"))
                .andExpect(jsonPath("$.userName").value("Sarma"))
                .andExpect(jsonPath("$.employeeCode").value("EMP1"));
    }

    /** PUT — negative. A bad email never calls replace. */
    @Test
    void replace_returns400WhenEmailIsInvalid() throws Exception {
        mockMvc.perform(put("/api/users/{id}", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userName\":\"Sarma\",\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"));

        verify(userService, never()).replace(any(), any(), any());
    }

    /** PATCH — positive. Only the email is sent. The name argument is null. */
    @Test
    void patch_changesOnlyTheEmail() throws Exception {
        when(userService.patch("1", null, "new@example.com"))
                .thenReturn(new User("1", "Abhijit", "new@example.com"));

        mockMvc.perform(patch("/api/users/{id}", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"new@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userName").value("Abhijit"))
                .andExpect(jsonPath("$.email").value("new@example.com"));
    }

    /** PATCH — negative. The service rejects a blank name. The handler writes 400. */
    @Test
    void patch_returns400WhenTheServiceRejectsTheName() throws Exception {
        when(userService.patch("1", "  ", null)).thenThrow(new InvalidUserException());

        mockMvc.perform(patch("/api/users/{id}", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userName\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid user"));
    }

    /** DELETE — positive. 204 and no body. */
    @Test
    void delete_returns204() throws Exception {
        mockMvc.perform(delete("/api/users/{id}", "1"))
                .andExpect(status().isNoContent());

        verify(userService).delete("1");
    }

    /** DELETE — negative. Same 404 shape as GET. */
    @Test
    void delete_returns404WhenTheUserDoesNotExist() throws Exception {
        org.mockito.Mockito.doThrow(new UserNotFoundException("99")).when(userService).delete("99");

        mockMvc.perform(delete("/api/users/{id}", "99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("User not found"))
                .andExpect(jsonPath("$.detail").value("User not found: 99"));
    }
}
