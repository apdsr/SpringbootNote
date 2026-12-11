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

import com.codettest.sampleProject.exception.AdminNotFoundException;
import com.codettest.sampleProject.exception.IdempotencyConflictException;
import com.codettest.sampleProject.exception.InvalidAdminException;
import com.codettest.sampleProject.model.Admin;
import com.codettest.sampleProject.service.AdminService;
import com.codettest.sampleProject.service.IdempotencyService;
import com.codettest.sampleProject.service.IdempotentResult;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Interview: controller test. Say which layer this is.
 *
 * "@WebMvcTest(AdminController.class) starts only the web slice: this controller,
 * Jackson, validation, and ApiExceptionHandler. It does not start JPA or H2.
 * @MockitoBean replaces AdminService in the Spring context, so I decide what
 * the service returns with when(...).thenReturn or thenThrow.
 *
 * MockMvc.perform sends a fake HTTP request. No port is opened.
 * andExpect checks status, headers, and JSON.
 *
 * any(Admin.class) is required on save. The controller does new Admin(...),
 * so eq(myInstance) would not match.
 *
 * Four cases, which is what I list for one endpoint:
 * positive create (201 and Location),
 * negative validation (400, and the service was not called),
 * positive read (200),
 * negative read (404 ProblemDetail)."
 *
 * Follow-up questions:
 *
 * Q: @WebMvcTest, @SpringBootTest, or @DataJpaTest?
 * A: @WebMvcTest loads MVC and the named controller. @DataJpaTest loads JPA
 *    and H2. @SpringBootTest loads everything; with webEnvironment = RANDOM_PORT
 *    it starts a real server for TestRestTemplate or WebTestClient.
 *
 * Q: Why does the 500 test pass a RuntimeException message about SQL?
 * A: To prove that message is not in the response. detail is a fixed sentence.
 *
 * Q: How would I test security on these endpoints?
 * A: Add spring-security-test and use @WithMockUser, or .with(user("x")) on
 *    the request. Without a user the request would get 401.
 */
@WebMvcTest(AdminController.class)
class AdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AdminService adminService;

    @MockitoBean
    private IdempotencyService idempotencyService;

    /**
     * Positive. Stub the service, then check 201, Location, and the response DTO.
     * Location is http://localhost/admin/1 because MockMvc has no real host.
     */
    @Test
    void create_returns201LocationAndBody() throws Exception {
        when(adminService.save(any(Admin.class))).thenReturn(new Admin("1", "Abhijit"));
        when(idempotencyService.fingerprint(any(), any(), any())).thenReturn("fp");
        when(idempotencyService.run(any(), any(), any())).thenAnswer(invocation -> {
            Supplier<IdempotentResult> work = invocation.getArgument(2);
            return work.get();
        });

        mockMvc.perform(post("/admin")
                        .header("Idempotency-Key", "create-admin-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"1\",\"name\":\"Abhijit\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/admin/1"))
                .andExpect(jsonPath("$.id").value("1"))
                .andExpect(jsonPath("$.name").value("Abhijit"));
    }

    /**
     * Negative, and an interaction check.
     * @NotBlank fails before the controller method. never() proves save was not called.
     * The body is ProblemDetail plus the errors extension from ApiExceptionHandler.
     * Whitespace is blank, so "  " is rejected the same way as a missing name.
     */
    @Test
    void create_returns400AndFieldErrorWhenNameIsBlank() throws Exception {
        mockMvc.perform(post("/admin")
                        .header("Idempotency-Key", "create-admin-blank")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"1\",\"name\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"))
                .andExpect(jsonPath("$.errors[?(@.field == 'name')].message").value("name is required"));

        verify(adminService, never()).save(any());
    }

    /** Same key returns the stored 201. save is not called again. */
    @Test
    void create_replaysTheStoredResponseForTheSameKey() throws Exception {
        when(idempotencyService.fingerprint(any(), any(), any())).thenReturn("fp");
        when(idempotencyService.run(any(), any(), any())).thenReturn(
                new IdempotentResult(201, "http://localhost/admin/1", "{\"id\":\"1\",\"name\":\"Abhijit\"}"));

        mockMvc.perform(post("/admin")
                        .header("Idempotency-Key", "create-admin-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"1\",\"name\":\"Abhijit\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/admin/1"))
                .andExpect(jsonPath("$.name").value("Abhijit"));

        verify(adminService, never()).save(any());
    }

    /** Same key, different body. 409, and save is not called. */
    @Test
    void create_returns409WhenTheKeyIsReusedForADifferentBody() throws Exception {
        when(idempotencyService.fingerprint(any(), any(), any())).thenReturn("other");
        when(idempotencyService.run(any(), any(), any())).thenThrow(new IdempotencyConflictException());

        mockMvc.perform(post("/admin")
                        .header("Idempotency-Key", "create-admin-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"2\",\"name\":\"Sarma\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Idempotency conflict"));

        verify(adminService, never()).save(any());
    }

    /** The header is required. Without it the create method does not run. */
    @Test
    void create_returns400WhenTheIdempotencyKeyIsMissing() throws Exception {
        mockMvc.perform(post("/admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"1\",\"name\":\"Abhijit\"}"))
                .andExpect(status().isBadRequest());

        verify(adminService, never()).save(any());
    }

    /** Positive read. The JSON keys are the response record, not the entity fields. */
    @Test
    void get_returnsTheAdmin() throws Exception {
        when(adminService.getById("1")).thenReturn(new Admin("1", "Abhijit"));

        mockMvc.perform(get("/admin/{id}", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("1"))
                .andExpect(jsonPath("$.name").value("Abhijit"));
    }

    /**
     * Negative read. The mock throws the same exception the real service throws.
     * The advice maps it to 404. detail is the exception message.
     */
    @Test
    void get_returns404ProblemWhenTheAdminDoesNotExist() throws Exception {
        when(adminService.getById("99")).thenThrow(new AdminNotFoundException("99"));

        mockMvc.perform(get("/admin/{id}", "99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Admin not found"))
                .andExpect(jsonPath("$.detail").value("Admin not found: 99"));
    }

    /** PUT — positive. The path id is unchanged. The body supplies the new name. */
    @Test
    void replace_returnsTheUpdatedAdmin() throws Exception {
        when(adminService.replace("1", "Sarma")).thenReturn(new Admin("1", "Sarma"));

        mockMvc.perform(put("/admin/{id}", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Sarma\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("1"))
                .andExpect(jsonPath("$.name").value("Sarma"));
    }

    /** PUT — negative. @NotBlank fails before replace is called. */
    @Test
    void replace_returns400WhenNameIsBlank() throws Exception {
        mockMvc.perform(put("/admin/{id}", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"));

        verify(adminService, never()).replace(any(), any());
    }

    /** PUT — negative. The service throws. The global handler writes 404. */
    @Test
    void replace_returns404WhenTheAdminDoesNotExist() throws Exception {
        when(adminService.replace("99", "Sarma")).thenThrow(new AdminNotFoundException("99"));

        mockMvc.perform(put("/admin/{id}", "99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Sarma\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Admin not found"));
    }

    /** PATCH — positive. Only the sent field is passed to the service. */
    @Test
    void patch_returnsTheUpdatedAdmin() throws Exception {
        when(adminService.patch("1", "Sarma")).thenReturn(new Admin("1", "Sarma"));

        mockMvc.perform(patch("/admin/{id}", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Sarma\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Sarma"));
    }

    /** PATCH — negative. The service rejects a blank name. The handler maps it to 400. */
    @Test
    void patch_returns400WhenTheServiceRejectsTheName() throws Exception {
        when(adminService.patch("1", "  ")).thenThrow(new InvalidAdminException());

        mockMvc.perform(patch("/admin/{id}", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid admin"));
    }

    /** DELETE — positive. 204 and an empty body. */
    @Test
    void delete_returns204() throws Exception {
        mockMvc.perform(delete("/admin/{id}", "1"))
                .andExpect(status().isNoContent())
                .andExpect(jsonPath("$").doesNotExist());

        verify(adminService).delete("1");
    }

    /** DELETE — negative. Missing id is 404 from the same handler as GET. */
    @Test
    void delete_returns404WhenTheAdminDoesNotExist() throws Exception {
        org.mockito.Mockito.doThrow(new AdminNotFoundException("99")).when(adminService).delete("99");

        mockMvc.perform(delete("/admin/{id}", "99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Admin not found"));
    }

    /**
     * Global handler — last resort.
     * A RuntimeException is not a domain error. The body is a fixed sentence,
     * not the exception message.
     */
    @Test
    void get_returns500WhenTheServiceThrowsAnUnexpectedException() throws Exception {
        when(adminService.getById("1")).thenThrow(new RuntimeException("SQL syntax error near table"));

        mockMvc.perform(get("/admin/{id}", "1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.title").value("Internal error"))
                .andExpect(jsonPath("$.detail").value("Unexpected error"));
    }
}
