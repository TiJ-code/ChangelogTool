package tij.changelogs.versioning.api;

public class VersioningException extends Exception {
    public VersioningException(String message) {
        super(message);
    }

    public VersioningException(String message, Throwable cause) {
        super(message, cause);
    }
}
