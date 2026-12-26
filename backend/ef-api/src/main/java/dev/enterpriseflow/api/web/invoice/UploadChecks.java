package dev.enterpriseflow.api.web.invoice;

import dev.enterpriseflow.core.common.InvalidRequestException;
import java.io.IOException;
import java.util.Locale;
import org.springframework.web.multipart.MultipartFile;

/** Secure upload checks (INGEST-6, SEC-5): size, extension/content type and a look at the actual bytes. */
final class UploadChecks {

    static final long MAX_BYTES = 5L * 1024 * 1024;

    private UploadChecks() {
    }

    static byte[] xml(MultipartFile file) {
        byte[] bytes = read(file, ".xml");
        int i = firstNonWhitespace(bytes);
        if (i < 0 || bytes[i] != '<') {
            throw new InvalidRequestException("INVALID_FILE_CONTENT", "File does not look like XML", "file");
        }
        return bytes;
    }

    static byte[] csv(MultipartFile file) {
        byte[] bytes = read(file, ".csv");
        for (byte b : bytes) {
            if (b == 0) {
                throw new InvalidRequestException("INVALID_FILE_CONTENT", "File looks binary, not CSV", "file");
            }
        }
        return bytes;
    }

    private static byte[] read(MultipartFile file, String extension) {
        if (file == null || file.isEmpty()) {
            throw new InvalidRequestException("FILE_REQUIRED", "Upload a non-empty file in the 'file' field", "file");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new InvalidRequestException("FILE_TOO_LARGE", "Files may be at most 5 MB", "file");
        }
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        if (!name.endsWith(extension)) {
            throw new InvalidRequestException("INVALID_FILE_TYPE", "Expected a " + extension + " file", "file");
        }
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new InvalidRequestException("UNREADABLE_FILE", "Could not read the uploaded file", "file");
        }
    }

    private static int firstNonWhitespace(byte[] bytes) {
        int start = bytes.length >= 3 && (bytes[0] & 0xFF) == 0xEF && (bytes[1] & 0xFF) == 0xBB
                && (bytes[2] & 0xFF) == 0xBF ? 3 : 0;
        for (int i = start; i < bytes.length; i++) {
            if (!Character.isWhitespace(bytes[i])) {
                return i;
            }
        }
        return -1;
    }
}
