package com.immogest.ms.maintenanceservice.exception;

import java.time.Instant;
import java.util.List;

public record ApiErrorDto(
    Instant timestamp,
    int status,
    String error,
    String message,
    List<String> details
) {
    public static ApiErrorDto of(int status, String error, String message, List<String> details) {
        return new ApiErrorDto(Instant.now(), status, error, message, details);
    }
}
