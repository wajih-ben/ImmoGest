package com.immogest.core.dto;

/** Expected row version for a state changing command. */
public record VersionRequest(Integer expectedVersion) {
}
