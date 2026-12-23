package com.immogest.core.storage;

import java.nio.file.Path;

public record StoredDocument(Path path, String originalName, String mimeType, long size) {
}
