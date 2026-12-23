package com.immogest.core.storage;

import jakarta.enterprise.context.ApplicationScoped;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.LinkOption;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.UUID;

/** Stores validated uploads in the configured server directory. */
@ApplicationScoped
public class DocumentStorage {
    private static final int MAX_BYTES = 10 * 1024 * 1024;
    private final Path root;

    public DocumentStorage() {
        this(Path.of(System.getenv().getOrDefault("UPLOAD_STORAGE_DIR", "./data/uploads")));
    }

    DocumentStorage(Path root) {
        this.root = root.toAbsolutePath().normalize();
    }

    public StoredDocument save(InputStream input, String originalName, String declaredMime) {
        if (input == null) {
            throw new IllegalArgumentException("File is required");
        }
        String safeName = fileName(originalName);
        byte[] bytes;
        try {
            bytes = input.readNBytes(MAX_BYTES + 1);
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot read upload", exception);
        }
        if (bytes.length == 0 || bytes.length > MAX_BYTES) {
            throw new IllegalArgumentException("File must be between 1 byte and 10 MB");
        }
        FileType type = identify(bytes);
        if (!type.mime.equals(declaredMime) || !type.accepts(safeName)) {
            throw new IllegalArgumentException("File type does not match its content");
        }

        Path path = root.resolve(UUID.randomUUID() + type.extension).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("Invalid storage path");
        }
        try {
            Files.createDirectories(root);
            try (var output = Files.newOutputStream(path, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
                output.write(bytes);
            }
            return new StoredDocument(path, safeName, type.mime, bytes.length);
        } catch (IOException exception) {
            delete(path);
            throw new IllegalStateException("Cannot store upload", exception);
        }
    }

    public void delete(StoredDocument document) {
        delete(document.path());
    }

    public byte[] read(Path savedPath, long expectedSize) {
        if (savedPath == null || expectedSize < -1) {
            throw new IllegalArgumentException("Invalid stored document");
        }
        Path candidate = savedPath.toAbsolutePath().normalize();
        if (!candidate.startsWith(root)) {
            throw new SecurityException("Document path is outside upload storage");
        }
        try {
            Path realRoot = root.toRealPath();
            Path realFile = candidate.toRealPath();
            if (!realFile.startsWith(realRoot) || !Files.isRegularFile(realFile, LinkOption.NOFOLLOW_LINKS)) {
                throw new SecurityException("Document path is outside upload storage");
            }
            long size = Files.size(realFile);
            if (size == 0 || size > MAX_BYTES || expectedSize >= 0 && size != expectedSize) {
                throw new IllegalStateException("Stored document size is invalid");
            }
            byte[] bytes = Files.readAllBytes(realFile);
            if (bytes.length > MAX_BYTES || expectedSize >= 0 && bytes.length != expectedSize) {
                throw new IllegalStateException("Stored document changed during reading");
            }
            return bytes;
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot read stored document", exception);
        }
    }

    private void delete(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // The upload path remains outside the web root; operations can clean orphaned files.
        }
    }

    private String fileName(String originalName) {
        if (originalName == null || originalName.isBlank()) {
            throw new IllegalArgumentException("File name is required");
        }
        String name = originalName.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).trim();
        if (name.isEmpty() || name.length() > 255) {
            throw new IllegalArgumentException("Invalid file name");
        }
        return name;
    }

    private FileType identify(byte[] bytes) {
        if (bytes.length >= 5 && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D'
                && bytes[3] == 'F' && bytes[4] == '-') {
            return FileType.PDF;
        }
        if (bytes.length >= 3 && (bytes[0] & 0xff) == 0xff && (bytes[1] & 0xff) == 0xd8
                && (bytes[2] & 0xff) == 0xff) {
            return FileType.JPEG;
        }
        int[] png = {137, 80, 78, 71, 13, 10, 26, 10};
        if (bytes.length >= png.length) {
            boolean match = true;
            for (int i = 0; i < png.length; i++) {
                match &= (bytes[i] & 0xff) == png[i];
            }
            if (match) {
                return FileType.PNG;
            }
        }
        throw new IllegalArgumentException("Only PDF, JPEG and PNG are allowed");
    }

    private enum FileType {
        PDF("application/pdf", ".pdf"),
        JPEG("image/jpeg", ".jpg"),
        PNG("image/png", ".png");

        private final String mime;
        private final String extension;

        FileType(String mime, String extension) {
            this.mime = mime;
            this.extension = extension;
        }

        private boolean accepts(String name) {
            String lower = name.toLowerCase(Locale.ROOT);
            return lower.endsWith(extension) || this == JPEG && lower.endsWith(".jpeg");
        }
    }
}
