package com.immogest.core.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class DocumentStorageTest {
    @TempDir
    Path directory;

    @Test
    void storesPdfUnderRandomNameInsideConfiguredDirectory() {
        DocumentStorage storage = new DocumentStorage(directory);
        byte[] pdf = "%PDF-1.4\ncontent".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        StoredDocument stored = storage.save(new ByteArrayInputStream(pdf),
                "../../contract.pdf", "application/pdf");

        assertEquals("contract.pdf", stored.originalName());
        assertEquals("application/pdf", stored.mimeType());
        assertTrue(stored.path().startsWith(directory));
        assertFalse(stored.path().getFileName().toString().contains("contract"));
        assertTrue(Files.isRegularFile(stored.path()));
        storage.delete(stored);
        assertFalse(Files.exists(stored.path()));
    }

    @Test
    void rejectsMismatchedExtensionAndDeclaredMimeBeforeWriting() {
        DocumentStorage storage = new DocumentStorage(directory);
        byte[] pdf = "%PDF-1.4\ncontent".getBytes(java.nio.charset.StandardCharsets.US_ASCII);

        assertThrows(IllegalArgumentException.class,
                () -> storage.save(new ByteArrayInputStream(pdf), "photo.jpg", "image/jpeg"));
        assertFalse(Files.exists(directory.resolve("photo.jpg")));
    }

    @Test
    void rejectsFilesOverTenMegabytes() {
        DocumentStorage storage = new DocumentStorage(directory);
        byte[] oversized = new byte[10 * 1024 * 1024 + 1];
        oversized[0] = '%';
        oversized[1] = 'P';
        oversized[2] = 'D';
        oversized[3] = 'F';
        oversized[4] = '-';

        assertThrows(IllegalArgumentException.class,
                () -> storage.save(new ByteArrayInputStream(oversized), "large.pdf", "application/pdf"));
    }

    @Test
    void readsStoredFileOnlyWhenSizeMatches() {
        DocumentStorage storage = new DocumentStorage(directory);
        byte[] pdf = "%PDF-1.4\ncontent".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        StoredDocument saved = storage.save(new ByteArrayInputStream(pdf), "contract.pdf", "application/pdf");

        assertArrayEquals(pdf, storage.read(saved.path(), saved.size()));
        assertThrows(IllegalStateException.class, () -> storage.read(saved.path(), saved.size() + 1));
    }

    @Test
    void refusesPathOutsideConfiguredDirectory() {
        DocumentStorage storage = new DocumentStorage(directory);

        assertThrows(SecurityException.class,
                () -> storage.read(directory.getParent().resolve("outside.pdf"), -1));
    }
}
