package com.immogest.core.dto;

public record DownloadDto(String fileName, String mimeType, byte[] content) {
}
