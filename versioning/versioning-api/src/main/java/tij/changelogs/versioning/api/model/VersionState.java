package tij.changelogs.versioning.api.model;

import tij.changelogs.versioning.api.config.model.PhaseModel;

public record VersionState(PhaseModel phase, NumericVersion numeric, boolean snapshot) {
    public String numericVersion() {
        return numeric.toString();
    }

    public String value() {
        return numeric + (snapshot ? "-SNAPSHOT" : "");
    }

    public String component(String name) {
        return switch (name.toLowerCase()) {
            case "phase" -> phase.id();
            case "major" -> Integer.toString(numeric.major());
            case "minor" -> Integer.toString(numeric.minor());
            case "patch" -> Integer.toString(numeric.patch());
            case "numeric-version" -> numeric.toString();
            case "snapshot" -> snapshot ? "SNAPSHOT" : "";
            default -> throw new IllegalArgumentException(
                    "Unknown version component: " + name
                            + ". Expected phase, major, minor, patch, or snapshot");
        };
    }
}
