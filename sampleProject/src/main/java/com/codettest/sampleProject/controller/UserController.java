package com.codettest.sampleProject.controller;

import com.codettest.sampleProject.model.User;
import com.codettest.sampleProject.service.IdempotencyService;
import com.codettest.sampleProject.service.IdempotentResult;
import com.codettest.sampleProject.service.UserService;
import com.codettest.sampleProject.utility.CreateUserRequest;
import com.codettest.sampleProject.utility.IdempotentHttp;
import com.codettest.sampleProject.utility.PatchUserRequest;
import com.codettest.sampleProject.utility.UpdateUserRequest;
import com.codettest.sampleProject.utility.UserResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Interview: user HTTP edge. It maps HTTP to UserService and does not touch the repository.
 *
 * Say this:
 * "The resource is /api/users. GET with query params searches by the display name.
 * GET /{id} reads one row. POST creates and returns 201. PUT replaces userName
 * and email. PATCH changes only the fields that were sent. DELETE returns 204.
 * The id in Location is the id the service assigned, not the user name.
 * PUT and PATCH do not change that id.
 *
 * lastName is optional. I join the names here because that is the request shape.
 * A missing last name is left out. The old code returned the word null.
 *
 * @Validated on the class turns @NotBlank on a @RequestParam into a real check.
 * required = true only checks that the parameter is present. ?firstName= is
 * present and blank, so required = true would let it through."
 *
 * Follow-up questions:
 *
 * Q: @Valid or @Validated?
 * A: @Valid is Jakarta. On a @RequestBody it validates the record and nested
 *    objects. @Validated is Spring. On the class it turns on method validation,
 *    so @NotBlank on a @RequestParam is checked. It also supports groups.
 *
 * Q: Search found nothing. 200 or 404?
 * A: 200 with []. The collection exists and is empty. 404 is for
 *    /api/users/{id} when that one user does not exist.
 *
 * Q: A real search would return thousands of rows. What changes?
 * A: Accept a Pageable parameter and return Page or Slice. The repository
 *    method takes Pageable too, so the database applies LIMIT and OFFSET.
 *    For a deep feed, cursor paging on an indexed column is cheaper than OFFSET.
 *
 * Q: Why does the controller not return the User entity?
 * A: User has LAZY addresses and roles, and open-in-view is false. Jackson
 *    would throw LazyInitializationException, or with OSIV on it would run
 *    extra SQL while writing JSON. User to Address to User would also loop.
 *
 * Q: What is the Location header for?
 * A: The URL of the created resource. A client can GET it without building
 *    the URL itself. It uses the service-assigned id.
 *
 * Q: Which methods are idempotent?
 * A: GET, PUT, and DELETE. POST create is not, unless the client sends
 *    Idempotency-Key. The same key and body replay the first 201. User ids
 *    are generated, so without the key a retry would create a second user.
 */
@RestController
@RequestMapping("/api/users")
@Validated
public class UserController {

    private final UserService userService;
    private final IdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;

    public UserController(UserService userService, IdempotencyService idempotencyService,
                          ObjectMapper objectMapper) {
        this.userService = userService;
        this.idempotencyService = idempotencyService;
        this.objectMapper = objectMapper;
    }

    /**
     * Search. No match is an empty list, not 404. firstName is required.
     */
    @GetMapping
    public List<UserResponse> find(
            @RequestParam("firstName") @NotBlank(message = "firstName is required") String firstName,
            @RequestParam(value = "lastName", required = false) String lastName) {
        String name = lastName == null || lastName.isBlank() ? firstName : firstName + " " + lastName;
        return userService.findByUserName(name).stream().map(UserResponse::from).toList();
    }

    /**
     * Path variable, not ?id=. A missing row is UserNotFoundException from the
     * service, which the advice turns into 404. The path id is never null.
     */
    @GetMapping("/{id}")
    public UserResponse get(@PathVariable("id") String id) {
        return UserResponse.from(userService.getById(id));
    }

    /**
     * Same order as AdminController.create.
     * @Valid runs before this method, so a bad email never claims the key.
     * The service then assigns the id. Without the key, a retry would assign
     * a second id and insert a second user. With the same key and body, run()
     * returns the first 201 and does not call save.
     */
    @PostMapping
    public ResponseEntity<JsonNode> create(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreateUserRequest request,
            HttpServletRequest httpRequest) throws JsonProcessingException {
        String fingerprint = idempotencyService.fingerprint(
                "POST", httpRequest.getRequestURI(), objectMapper.writeValueAsString(request));
        IdempotentResult result = idempotencyService.run(idempotencyKey, fingerprint, () -> {
            User saved = userService.save(new User(null, request.userName(), request.email()));
            URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                    .path("/{id}")
                    .buildAndExpand(saved.getId())
                    .toUri();
            try {
                String body = objectMapper.writeValueAsString(UserResponse.from(saved));
                return new IdempotentResult(201, location.toString(), body);
            } catch (JsonProcessingException ex) {
                throw new IllegalStateException(ex);
            }
        });
        return IdempotentHttp.respond(result, objectMapper);
    }

    /** 200. Both fields are required. The path id is the row. It is not in the body. */
    @PutMapping("/{id}")
    public UserResponse replace(@PathVariable("id") String id,
                                @Valid @RequestBody UpdateUserRequest request) {
        return UserResponse.from(userService.replace(id, request.userName(), request.email()));
    }

    /**
     * 200. A null field was omitted. @Email still rejects a present but invalid email
     * before this method runs.
     */
    @PatchMapping("/{id}")
    public UserResponse patch(@PathVariable("id") String id,
                              @Valid @RequestBody PatchUserRequest request) {
        return UserResponse.from(userService.patch(id, request.userName(), request.email()));
    }

    /** 204 No Content. A missing id is 404, not a silent success. */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") String id) {
        userService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
