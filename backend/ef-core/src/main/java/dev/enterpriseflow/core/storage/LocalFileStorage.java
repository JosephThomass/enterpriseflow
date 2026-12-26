package dev.enterpriseflow.core.storage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Stores uploads under {@code ef.storage.local-dir} (a Docker volume locally). */
@Component
@ConditionalOnProperty(name = "ef.storage.provider", havingValue = "local", matchIfMissing = true)
public class LocalFileStorage implements FileStorage {

    private final Path root;

    public LocalFileStorage(@Value("${ef.storage.local-dir:./data/uploads}") String dir) {
        this.root = Path.of(dir).toAbsolutePath().normalize();
    }

    @Override
    public String store(String path, byte[] content, String contentType) {
        Path target = root.resolve(path).normalize();
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("Invalid storage path");
        }
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, content);
            return target.toUri().toString();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not store upload", e);
        }
    }
}
