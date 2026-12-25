package com.immogest.core.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class OverrideReasonValidator implements ConstraintValidator<OverrideReason, String> {
    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return value != null && !value.isBlank() && value.trim().length() <= 2000;
    }
}
