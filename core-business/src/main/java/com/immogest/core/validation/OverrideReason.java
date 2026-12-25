package com.immogest.core.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Requires a meaningful, bounded reason for an RM-02 manager override. */
@Target({ElementType.PARAMETER, ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = OverrideReasonValidator.class)
public @interface OverrideReason {
    String message() default "A justification of 1 to 2000 characters is required";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
