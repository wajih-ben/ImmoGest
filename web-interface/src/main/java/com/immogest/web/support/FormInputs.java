package com.immogest.web.support;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;

/**
 * Server-side parsing and validation helpers for E2 HTML form inputs before calling E1 EJBs.
 */
public final class FormInputs {

    private FormInputs() {
    }

    public static String trimToNull(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static String safeEcho(String raw) {
        return raw == null ? "" : raw;
    }

    public static String requiredText(String field, String raw, int maxLen, Map<String, String> errors) {
        String value = trimToNull(raw);
        if (value == null) {
            errors.put(field, "form.error.required");
            return null;
        }
        if (value.length() > maxLen) {
            errors.put(field, "form.error.max_length");
            return null;
        }
        return value;
    }

    public static String optionalText(String field, String raw, int maxLen, Map<String, String> errors) {
        String value = trimToNull(raw);
        if (value != null && value.length() > maxLen) {
            errors.put(field, "form.error.max_length");
            return null;
        }
        return value;
    }

    public static BigDecimal decimal(String field, String raw, boolean required, boolean strictlyPositive,
                                     int maxIntegerDigits, Map<String, String> errors) {
        String value = trimToNull(raw);
        if (value == null) {
            if (required) {
                errors.put(field, "form.error.required");
            }
            return null;
        }
        try {
            BigDecimal parsed = new BigDecimal(value);
            if (strictlyPositive ? parsed.signum() <= 0 : parsed.signum() < 0) {
                errors.put(field, strictlyPositive ? "form.error.positive_number" : "form.error.non_negative_number");
                return null;
            }
            if (parsed.scale() > 2 || parsed.precision() - parsed.scale() > maxIntegerDigits) {
                errors.put(field, "form.error.decimal_format");
                return null;
            }
            return parsed;
        } catch (NumberFormatException ex) {
            errors.put(field, "form.error.invalid_number");
            return null;
        }
    }

    public static Integer integer(String field, String raw, boolean required, Integer min, Integer max,
                                  Map<String, String> errors) {
        String value = trimToNull(raw);
        if (value == null) {
            if (required) {
                errors.put(field, "form.error.required");
            }
            return null;
        }
        try {
            int parsed = Integer.parseInt(value);
            if ((min != null && parsed < min) || (max != null && parsed > max)) {
                errors.put(field, "form.error.invalid_integer");
                return null;
            }
            return parsed;
        } catch (NumberFormatException ex) {
            errors.put(field, "form.error.invalid_integer");
            return null;
        }
    }

    public static Long longId(String field, String raw, boolean required, Map<String, String> errors) {
        String value = trimToNull(raw);
        if (value == null) {
            if (required) {
                errors.put(field, "form.error.required");
            }
            return null;
        }
        try {
            long parsed = Long.parseLong(value);
            if (parsed <= 0) {
                errors.put(field, "form.error.invalid_id");
                return null;
            }
            return parsed;
        } catch (NumberFormatException ex) {
            errors.put(field, "form.error.invalid_id");
            return null;
        }
    }

    public static LocalDate localDate(String field, String raw, boolean required, Map<String, String> errors) {
        String value = trimToNull(raw);
        if (value == null) {
            if (required) {
                errors.put(field, "form.error.required");
            }
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException ex) {
            errors.put(field, "form.error.invalid_date");
            return null;
        }
    }

    public static String email(String field, String raw, boolean required, Map<String, String> errors) {
        String value = required
                ? requiredText(field, raw, 150, errors)
                : optionalText(field, raw, 150, errors);
        if (value != null && !value.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            errors.put(field, "form.error.invalid_email");
            return null;
        }
        return value;
    }

    public static boolean checkbox(String raw) {
        return "true".equalsIgnoreCase(raw) || "on".equalsIgnoreCase(raw) || "1".equals(raw);
    }
}
