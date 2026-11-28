package tij.changelogs.versioning.api.model;

import java.util.Objects;

public record NumericVersion(int major, int minor, int patch) {
    public NumericVersion {
        if (major < 0 || minor < 0 || patch < 0) {
            throw new IllegalArgumentException("Version components cannot be negative");
        }
    }

    public NumericVersion bump(String component) {
        return switch (Objects.requireNonNull(component).toLowerCase()) {
            case "major" -> new NumericVersion(major + 1, 0, 0);
            case "minor" -> new NumericVersion(major, minor + 1, 0);
            case "patch" -> new NumericVersion(major, minor, patch + 1);
            default -> throw new IllegalArgumentException("Bump must be major, minor, or patch");
        };
    }

    @Override
    public String toString() {
        return major + "." + minor + "." + patch;
    }
}
