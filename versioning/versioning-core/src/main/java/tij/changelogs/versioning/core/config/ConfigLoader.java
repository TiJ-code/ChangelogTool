package tij.changelogs.versioning.core.config;

import tij.changelogs.versioning.api.config.model.VersioningConfig;

import java.io.InputStream;
import java.util.Objects;

/**
 * Convenience class for loading and managing the versioning configuration.
 * Provides static factory methods for common use cases.
 */
public final class ConfigLoader {

    private static VersioningConfig cachedConfig;

    private ConfigLoader() {}

    /**
     * Loads the default configuration from the classpath resource.
     *
     * @return the loaded VersioningConfig
     * @throws ConfigParseException if parsing fails
     */
    public static VersioningConfig loadDefaultConfig() throws ConfigParseException {
        try (InputStream input = ConfigLoader.class.getResourceAsStream("/versioning_config.xml")) {
            if (input == null) {
                throw new ConfigParseException("Configuration file not found: /versioning_config.xml");
            }
            return loadConfig(input);
        } catch (Exception e) {
            throw new ConfigParseException("Failed to load default configuration: " + e.getMessage(), e);
        }
    }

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

    /**
     * Loads and caches the default configuration.
     * Subsequent calls return the cached instance.
     *
     * @return the cached VersioningConfig
     * @throws ConfigParseException if parsing fails on the first call
     */
    public static VersioningConfig getDefaultConfigCached() throws ConfigParseException {
        if (cachedConfig == null) {
            cachedConfig = loadDefaultConfig();
        }
        return cachedConfig;
    }

    /**
     * Clears the cached configuration.
     * Useful for testing or reloading configuration.
     */
    public static void clearCache() {
        cachedConfig = null;
    }
}
