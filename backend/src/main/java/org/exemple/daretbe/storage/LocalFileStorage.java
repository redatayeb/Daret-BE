package org.exemple.daretbe.storage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.exemple.daretbe.config.StorageProperties;
import org.exemple.daretbe.exception.ResourceNotFoundException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "daret.storage.type", havingValue = "local", matchIfMissing = true)
public class LocalFileStorage implements FileStorage {

    private final Path baseDir;

    public LocalFileStorage(StorageProperties properties) {
        this.baseDir = Path.of(properties.basePath()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.baseDir);
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to initialize storage directory", ex);
        }
    }

    @Override
    public String save(byte[] content, String safeExtension) {
        String filename = UUID.randomUUID() + safeExtension;
        Path target = resolveInsideBase(filename);
        try {
            Files.write(target, content);
            return filename;
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to store proof file", ex);
        }
    }

    @Override
    public Resource load(String storedFilename) {
        Path target = resolveInsideBase(storedFilename);
        if (!Files.exists(target) || !Files.isRegularFile(target)) {
            throw new ResourceNotFoundException("Stored proof file not found");
        }
        return new FileSystemResource(target);
    }

    @Override
    public void delete(String storedFilename) {
        Path target = resolveInsideBase(storedFilename);
        try {
            Files.deleteIfExists(target);
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to delete proof file", ex);
        }
    }

    private Path resolveInsideBase(String storedFilename) {
        if (storedFilename == null || storedFilename.isBlank()) {
            throw new IllegalArgumentException("Stored filename must not be blank");
        }
        Path resolved = baseDir.resolve(storedFilename).normalize();
        if (!resolved.startsWith(baseDir) || !resolved.getParent().equals(baseDir)) {
            throw new SecurityException("Invalid storage path");
        }
        return resolved;
    }
}
