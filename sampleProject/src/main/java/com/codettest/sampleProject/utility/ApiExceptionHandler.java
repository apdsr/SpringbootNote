package com.codettest.sampleProject.utility;

import com.codettest.sampleProject.exception.AdminNotFoundException;
import com.codettest.sampleProject.exception.IdempotencyConflictException;
import com.codettest.sampleProject.exception.IdempotencyInProgressException;
import com.codettest.sampleProject.exception.InvalidAdminException;
import com.codettest.sampleProject.exception.InvalidUserException;
import com.codettest.sampleProject.exception.UserNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Interview: the global exception handler. One class for every controller.
 * Controllers do not catch exceptions.
 *
 * Say this:
 * "@RestControllerAdvice with no basePackages is global: AdminController and
 * UserController both land here. I do not write a try/catch in each method,
 * and I do not write a second advice per controller. @ExceptionHandler methods
 * run when that exception leaves a controller. The body is ProblemDetail,
 * RFC 9457 (it replaced RFC 7807). Content-Type is application/problem+json.
 *
 * The standard fields are:
 * type   — a URI that names the kind of problem. about:blank means 'see the status'.
 * title  — short and stable. Clients and docs use this. Do not reword it later.
 * status — the HTTP status, repeated in the body so a log of the body is enough.
 * detail — what happened this time. Safe for the caller. No stack trace, no SQL.
 * instance — the request path.
 *
 * errors is not in the standard. setProperty adds it. Field errors go here so
 * the UI can mark a field. @Valid on a body throws MethodArgumentNotValidException.
 * @NotBlank on a query parameter throws ConstraintViolationException.
 * I handle both, and both write the same errors list.
 *
 * Extending ResponseEntityExceptionHandler also covers bad JSON and a missing
 * body. If I wrote my own handler and did not extend this class, those
 * failures would go back to Boot's old timestamp/error/path JSON.
 *
 * 404 is for a missing resource. 400 is for a bad request. 204 is not an error.
 * I do not use 200 with an error flag in the JSON.
 *
 * Anything else is Exception. That handler is last because it is the least
 * specific type. The detail is a fixed sentence. The real message is logged,
 * not returned, so a SQL error does not reach the client."
 *
 * Follow-up questions:
 *
 * Q: @ControllerAdvice or @RestControllerAdvice?
 * A: @RestControllerAdvice is @ControllerAdvice plus @ResponseBody. With plain
 *    @ControllerAdvice each handler needs @ResponseBody, or the return value is
 *    taken as a view name.
 *
 * Q: Two handlers match one exception. Which runs?
 * A: The one for the closest type in the class hierarchy. UserNotFoundException
 *    goes to its own handler, not to Exception. Across several advice classes,
 *    @Order decides.
 *
 * Q: Can an advice cover only some controllers?
 * A: Yes: basePackages, assignableTypes, or annotations on @RestControllerAdvice.
 *    With none, as here, it applies to every controller.
 *
 * Q: Does this catch an exception thrown in a servlet Filter?
 * A: No. The advice runs inside DispatcherServlet. A filter runs before it,
 *    so its exception goes to Boot's /error endpoint. Spring Security failures
 *    are a common example; they use AuthenticationEntryPoint instead.
 *
 * Q: Do I need spring.mvc.problemdetails.enabled=true?
 * A: Not here. That property registers Boot's own ResponseEntityExceptionHandler.
 *    This class extends it already. Turning both on gives two handlers.
 *
 * Q: How would you trace one failed request across services?
 * A: Add a trace id to the log and to the ProblemDetail, for example a
 *    traceId property from Micrometer Tracing. Support can then find the log line.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    /** Service says the id is not in the database. Status 404. */
    @ExceptionHandler(AdminNotFoundException.class)
    ProblemDetail notFound(AdminNotFoundException ex, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Admin not found");
        problem.setType(URI.create("about:blank"));
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    /** Service says the user id is not in the database. Status 404. */
    @ExceptionHandler(UserNotFoundException.class)
    ProblemDetail userNotFound(UserNotFoundException ex, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("User not found");
        problem.setType(URI.create("about:blank"));
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    /**
     * Service rejected the values. This is the backup for callers that skip
     * the controller. HTTP callers normally fail earlier, in @Valid.
     */
    @ExceptionHandler(InvalidAdminException.class)
    ProblemDetail invalid(InvalidAdminException ex, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setTitle("Invalid admin");
        problem.setType(URI.create("about:blank"));
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    /** The key was reused for a different body, or the first request is still running. */
    @ExceptionHandler({IdempotencyConflictException.class, IdempotencyInProgressException.class})
    ProblemDetail idempotency(RuntimeException ex, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle(ex instanceof IdempotencyInProgressException
                ? "Idempotency in progress"
                : "Idempotency conflict");
        problem.setType(URI.create("about:blank"));
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    /** Same backup as InvalidAdminException, for a user saved outside HTTP. */
    @ExceptionHandler(InvalidUserException.class)
    ProblemDetail invalidUser(InvalidUserException ex, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setTitle("Invalid user");
        problem.setType(URI.create("about:blank"));
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    /**
     * @NotBlank on a query parameter or path variable failed.
     * That is a ConstraintViolationException, not MethodArgumentNotValidException.
     * @Valid on a body throws the other one. Both become the same errors list.
     */
    @ExceptionHandler(ConstraintViolationException.class)
    ProblemDetail constraintViolation(ConstraintViolationException ex, HttpServletRequest request) {
        List<Map<String, String>> errors = ex.getConstraintViolations().stream()
                .map(violation -> Map.of(
                        "field", violation.getPropertyPath().toString(),
                        "message", violation.getMessage()))
                .toList();
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Request validation failed");
        problem.setTitle("Invalid request");
        problem.setType(URI.create("about:blank"));
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("errors", errors);
        return problem;
    }

    /**
     * This is step 5 of @Valid. The exception carries one FieldError per
     * failed annotation. field is "name", message is "name is required".
     * The controller method did not run, so the idempotency key was not claimed.
     */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        List<Map<String, String>> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(field -> Map.of(
                        "field", field.getField(),
                        "message", field.getDefaultMessage() == null ? "invalid" : field.getDefaultMessage()))
                .toList();

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Request validation failed");
        problem.setTitle("Invalid request");
        problem.setType(URI.create("about:blank"));
        problem.setProperty("errors", errors);
        return ResponseEntity.badRequest().body(problem);
    }

    /**
     * Last resort. More specific handlers above win for 400 and 404.
     * The response does not include ex.getMessage().
     */
    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception ex, HttpServletRequest request) {
        log.error("Unhandled error on {}", request.getRequestURI(), ex);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error");
        problem.setTitle("Internal error");
        problem.setType(URI.create("about:blank"));
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }
}
