package tij.changelogs.versioning.core.config;

import tij.changelogs.versioning.api.config.model.VersioningConfig;

import java.io.InputStream;
import java.util.Objects;

/**
 * Convenience class for loading and managing the versioning configuration.
 * Provides static factory methods for common use cases.
 */
public final class ConfigLoader {

    private ConfigLoader() {}

    /**
     * Loads the configuration from an input stream.
     *
     * @param input the input stream containing the XML configuration
     * @return the loaded VersioningConfig
     * @throws ConfigParseException if parsing fails
     */
    public static VersioningConfig loadConfig(InputStream input) throws ConfigParseException {
        Objects.requireNonNull(input, "Input stream cannot be null");
        return new ConfigParser().parse(input);
    }

}
