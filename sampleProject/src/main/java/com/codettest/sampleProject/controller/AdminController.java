package com.codettest.sampleProject.controller;

import com.codettest.sampleProject.model.Admin;
import com.codettest.sampleProject.service.AdminService;
import com.codettest.sampleProject.service.IdempotencyService;
import com.codettest.sampleProject.service.IdempotentResult;
import com.codettest.sampleProject.utility.AdminResponse;
import com.codettest.sampleProject.utility.CreateAdminRequest;
import com.codettest.sampleProject.utility.IdempotentHttp;
import com.codettest.sampleProject.utility.PatchAdminRequest;
import com.codettest.sampleProject.utility.UpdateAdminRequest;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Interview: this class is only the HTTP edge. It does not hold business rules
 * and it does not talk to the database.
 *
 * Say this:
 * "@RestController is @Controller plus @ResponseBody, so the return value is
 * the response body, written as JSON. @RequestMapping("/admin") is the prefix
 * for every method. POST creates. GET reads. PUT replaces. PATCH changes only
 * the fields that were sent. DELETE removes. I do not use /save in the URL:
 * the verb already says what the call does."
 *
 * "The client sends CreateAdminRequest and receives AdminResponse. The JPA
 * entity stays inside the service. If I returned Admin, a new column or a lazy
 * relation would leak into the API, and a bidirectional mapping can loop forever
 * in JSON."
 *
 * "One constructor, so Spring injects AdminService. @Autowired is optional
 * when there is only one constructor. I still use constructor injection so the
 * field is final and a unit test can pass a mock without starting Spring."
 *
 * Flow of POST /admin:
 * 1. Jackson builds a CreateAdminRequest from the JSON.
 * 2. @Valid runs Bean Validation. A blank id or name throws
 *    MethodArgumentNotValidException. This method is not called.
 *    ApiExceptionHandler turns that into HTTP 400.
 * 3. The controller maps the request to an Admin and calls the service.
 * 4. 201 Created, Location header, and the response body.
 *
 * A path variable that matched this route is never null. Do not write
 * if (id == null). A missing admin is AdminNotFoundException from the service,
 * which the advice turns into 404.
 *
 * PUT sends the whole replacement. name is required. The id in the path is the
 * row that changes. The body does not carry an id, so the client cannot move
 * the row to another key.
 * PATCH sends only what changed. A missing name leaves the column alone.
 * DELETE returns 204 and no body. A missing id is still 404, not a silent 204.
 *
 * Follow-up questions:
 *
 * Q: Which of these methods are idempotent?
 * A: GET, PUT, and DELETE. Calling them twice leaves the same server state.
 *    A second DELETE here returns 404, but the row is still gone, so it is
 *    idempotent. Idempotency is about state, not the status code. POST is not:
 *    it can create a second resource.
 *
 * Q: PUT or PATCH?
 * A: PUT sends the whole resource. A field left out is a validation error.
 *    PATCH sends only the fields to change. PATCH is not idempotent by
 *    definition: "add 1 to the balance" would change state each time.
 *
 * Q: @Controller or @RestController?
 * A: @Controller returns a view name. @RestController adds @ResponseBody, so
 *    the return value is written by Jackson.
 *
 * Q: @PathVariable or @RequestParam?
 * A: The path names the resource: /admin/1. A query parameter filters or
 *    pages a collection: /api/users?firstName=. A path variable that matched
 *    the route is never null.
 *
 * Q: What happens with no Content-Type, bad JSON, or the wrong verb?
 * A: 415, 400, and 405. ResponseEntityExceptionHandler, which the global
 *    handler extends, maps these Spring exceptions to ProblemDetail.
 *
 * Q: Why only some methods return ResponseEntity?
 * A: A plain return value is 200. ResponseEntity is for a different status
 *    or a header: 201 with Location, 204 with no body.
 *
 * Q: Which methods are idempotent?
 * A: GET, PUT, and DELETE. Repeating them does not create a second row.
 *    POST is not, so create requires Idempotency-Key. The same key and body
 *    returns the first 201. A different body with that key is 409.
 */
@RestController
@RequestMapping("/admin")
public class AdminController {

    private final AdminService adminService;
    private final IdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;

    public AdminController(AdminService adminService, IdempotencyService idempotencyService,
                           ObjectMapper objectMapper) {
        this.adminService = adminService;
        this.idempotencyService = idempotencyService;
        this.objectMapper = objectMapper;
    }

    /**
     * One POST, in the order Spring actually runs it.
     *
     * Example that creates admin 1:
     *   POST /admin
     *   Idempotency-Key: 4f1c2a80-7b31-4e5a-9c22-1a0e6d8b9f10
     *   {"id":"1","name":"Abhijit"}
     *
     * 1. The header is resolved first. No Idempotency-Key is 400, and this
     *    method is not called.
     * 2. Jackson builds a CreateAdminRequest from the JSON.
     * 3. @Valid runs the @NotBlank checks. {"id":"1","name":"  "} throws
     *    MethodArgumentNotValidException. This method is not called, so no
     *    idempotency row is written. The client can fix the body and reuse
     *    the same key. ApiExceptionHandler turns it into 400 with an errors list.
     * 4. fingerprint hashes POST + /admin + the JSON. The same bytes always
     *    produce the same hash.
     * 5. IdempotencyService.run decides:
     *    - key never seen: insert the key, call save, store 201 + Location + body.
     *    - key seen, same hash: return the stored 201. save is not called.
     *    - key seen, different hash: 409. The key was used for another request.
     * 6. IdempotentHttp writes the stored JSON back as the response body.
     *
     * A retry after a timeout is step 5, second case. One admin row, same Location.
     */
    @PostMapping
    public ResponseEntity<JsonNode> create(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreateAdminRequest request,
            HttpServletRequest httpRequest) throws JsonProcessingException {
        String fingerprint = idempotencyService.fingerprint(
                "POST", httpRequest.getRequestURI(), objectMapper.writeValueAsString(request));
        IdempotentResult result = idempotencyService.run(idempotencyKey, fingerprint, () -> {
            Admin saved = adminService.save(new Admin(request.id(), request.name()));
            URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                    .path("/{id}")
                    .buildAndExpand(saved.getId())
                    .toUri();
            try {
                String body = objectMapper.writeValueAsString(AdminResponse.from(saved));
                return new IdempotentResult(201, location.toString(), body);
            } catch (JsonProcessingException ex) {
                throw new IllegalStateException(ex);
            }
        });
        return IdempotentHttp.respond(result, objectMapper);
    }

    /**
     * No ResponseEntity: a returned object is HTTP 200. The service throws when
     * the id does not exist, so this method has no else branch for "not found".
     */
    @GetMapping("/{id}")
    public AdminResponse get(@PathVariable("id") String id) {
        return AdminResponse.from(adminService.getById(id));
    }

    /** 200. The existing row is replaced. A missing id is 404 from the service. */
    @PutMapping("/{id}")
    public AdminResponse replace(@PathVariable("id") String id,
                                 @Valid @RequestBody UpdateAdminRequest request) {
        return AdminResponse.from(adminService.replace(id, request.name()));
    }

    /** 200. Null name means the field was omitted. The service does not save then. */
    @PatchMapping("/{id}")
    public AdminResponse patch(@PathVariable("id") String id,
                               @Valid @RequestBody PatchAdminRequest request) {
        return AdminResponse.from(adminService.patch(id, request.name()));
    }

    /** 204 No Content. There is no body. A missing id is 404, not 204. */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") String id) {
        adminService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
