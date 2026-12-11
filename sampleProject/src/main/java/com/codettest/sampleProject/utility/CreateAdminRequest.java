package com.codettest.sampleProject.utility;

import jakarta.validation.constraints.NotBlank;

/**
 * Interview: request DTO. The JSON body is mapped to this record, not to the entity.
 *
 * Say this:
 * "A record is immutable, has a constructor, accessors, equals, and hashCode.
 * Jackson uses the canonical constructor, so I do not write a setter.
 * @NotBlank means null, empty, and whitespace all fail. @NotNull would allow \"\".
 *
 * How @Valid works, in order:
 * 1. Jackson has already built this record from the JSON.
 * 2. Spring sees @Valid on the controller parameter and calls the Bean
 *    Validation validator (Hibernate Validator, from the validation starter).
 * 3. The validator reads @NotBlank on id and name. It does not read the
 *    controller method. There is no validation code in the method.
 * 4. A failure is a FieldError whose message is the one written below,
 *    "id is required" or "name is required".
 * 5. Spring throws MethodArgumentNotValidException and does not call the
 *    controller method. ApiExceptionHandler.handleMethodArgumentNotValid
 *    writes those FieldErrors into the ProblemDetail errors list.
 * Without @Valid, steps 2 to 5 do not happen and a blank name reaches the method.
 *
 * I do not put @NotBlank on the JPA entity. Validation is an API rule.
 * The service still checks blank values, because a Kafka listener or another
 * service can call it without going through this controller."
 *
 * Follow-up questions:
 *
 * Q: The client sends an extra field, "role": "SUPER". What happens?
 * A: Boot's Jackson ignores unknown properties by default, so it is dropped.
 *    That is also why a DTO is safer than binding the entity: a field the
 *    client should not set does not exist here.
 *
 * Q: @NotNull, @NotEmpty, or @NotBlank?
 * A: @NotNull rejects null. @NotEmpty also rejects "". @NotBlank also rejects "  ".
 *
 * Q: Where do the messages come from?
 * A: The message attribute. In a real project use a key such as {admin.name.required}
 *    in ValidationMessages.properties, so it can be translated.
 */
public record CreateAdminRequest(
        @NotBlank(message = "id is required") String id,
        @NotBlank(message = "name is required") String name) {
}
