package tij.changelogs.versioning.core.config;

/**
 * Exception thrown when configuration parsing fails.
 */
public class ConfigParseException extends Exception {

    public ConfigParseException(String message) {
        super(message);
    }

    public ConfigParseException(String message, Throwable cause) {
        super(message, cause);
    }
}
