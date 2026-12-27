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

    // S-15 : le type reel est lu dans le contenu (magic bytes), jamais
    // dans le nom ni dans le MIME declare par le client.
    @Test
    void rejectsExecutableRenamedAsPdf() {
        DocumentStorage storage = new DocumentStorage(directory);
        byte[] executable = {'M', 'Z', (byte) 0x90, 0x00, 0x03, 0x00};

        assertThrows(IllegalArgumentException.class,
                () -> storage.save(new ByteArrayInputStream(executable),
                        "contrat.pdf", "application/pdf"));
    }

    @Test
    void rejectsHtmlScriptRenamedAsPng() {
        DocumentStorage storage = new DocumentStorage(directory);
        byte[] html = "<script>alert(1)</script>"
                .getBytes(java.nio.charset.StandardCharsets.US_ASCII);

        assertThrows(IllegalArgumentException.class,
                () -> storage.save(new ByteArrayInputStream(html),
                        "photo.png", "image/png"));
    }

    @Test
    void rejectsDangerousAndDoubleExtensionsEvenWithValidContent() {
        DocumentStorage storage = new DocumentStorage(directory);
        byte[] pdf = "%PDF-1.4\ncontent".getBytes(java.nio.charset.StandardCharsets.US_ASCII);

        assertThrows(IllegalArgumentException.class,
                () -> storage.save(new ByteArrayInputStream(pdf),
                        "shell.php", "application/pdf"));
        assertThrows(IllegalArgumentException.class,
                () -> storage.save(new ByteArrayInputStream(pdf),
                        "contrat.pdf.exe", "application/pdf"));
        assertThrows(IllegalArgumentException.class,
                () -> storage.save(new ByteArrayInputStream(pdf),
                        "contrat.pdf", "image/png"));
    }

    @Test
    void rejectsEmptyFile() {
        DocumentStorage storage = new DocumentStorage(directory);

        assertThrows(IllegalArgumentException.class,
                () -> storage.save(new ByteArrayInputStream(new byte[0]),
                        "vide.pdf", "application/pdf"));
    }

    @Test
    void storesJpegAndPngUnderRandomNamesWithRealMime() {
        DocumentStorage storage = new DocumentStorage(directory);
        byte[] jpeg = {(byte) 0xff, (byte) 0xd8, (byte) 0xff, (byte) 0xe0, 0x00, 0x10};
        byte[] png = {(byte) 137, 80, 78, 71, 13, 10, 26, 10, 0x00, 0x00};

        StoredDocument storedJpeg = storage.save(new ByteArrayInputStream(jpeg),
                "photo.jpeg", "image/jpeg");
        StoredDocument storedPng = storage.save(new ByteArrayInputStream(png),
                "diagnostic.png", "image/png");

        assertEquals("image/jpeg", storedJpeg.mimeType());
        assertTrue(storedJpeg.path().getFileName().toString().endsWith(".jpg"));
        assertFalse(storedJpeg.path().getFileName().toString().contains("photo"));
        assertEquals("image/png", storedPng.mimeType());
        assertTrue(storedPng.path().getFileName().toString().endsWith(".png"));
        assertTrue(storedJpeg.path().startsWith(directory));
        assertTrue(storedPng.path().startsWith(directory));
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
