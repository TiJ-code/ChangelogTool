package tij.changelogs.markdown;

import tij.changelogs.versioning.api.model.NumericVersion;

import java.nio.file.Path;

public final class CliParser {
    private CliParser() {}

    public record Options(Path config, NumericVersion numericVersion, String phase) {}

    public static Options parse(String[] args) {
        Path config = null;
        NumericVersion numericVersion = null;
        String phase = null;
        for (String arg : args) {
            if (arg.startsWith("--numeric-version=")) {
                numericVersion = parseVersion(arg.substring("--numeric-version=".length()));
            } else if (arg.startsWith("--phase=")) {
                phase = arg.substring("--phase=".length());
            } else if (arg.startsWith("--")) {
                throw new IllegalArgumentException("Unknown argument: " + arg);
            } else if (config == null) {
                config = Path.of(arg);
            } else {
                throw new IllegalArgumentException("Only one configuration file is allowed");
            }
        }
        if (config == null || numericVersion == null) {
            throw new IllegalArgumentException(
                    "Usage: <config.xml> --numeric-version=major.minor.patch [--phase=name]");
        }
        return new Options(config, numericVersion, phase);
    }

    private static NumericVersion parseVersion(String value) {
        String[] parts = value.split("\\.", -1);
        if (parts.length != 3) {
            throw new IllegalArgumentException("Numeric version must be major.minor.patch");
        }
        try {
            return new NumericVersion(
                    Integer.parseInt(parts[0]),
                    Integer.parseInt(parts[1]),
                    Integer.parseInt(parts[2]));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Numeric version must be major.minor.patch", e);
        }
    }
}
