package dev.enterpriseflow.core.storage;

/** Port for storing raw uploaded files (local disk in dev, Cloud Storage in GCP). Returns a URI. */
public interface FileStorage {

    String store(String path, byte[] content, String contentType);
}
