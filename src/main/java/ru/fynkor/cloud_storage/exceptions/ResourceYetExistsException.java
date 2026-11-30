package ru.fynkor.cloud_storage.exceptions;

public class ResourceYetExistsException extends RuntimeException {
    public ResourceYetExistsException(String path) {
        super("Resource yet exists with path: " + path);
    }
}
