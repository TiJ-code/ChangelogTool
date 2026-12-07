package tij.changelogs.config.model;

public record ArchiveConfig(String hierarchy, boolean appendNumericVersionDirectory) {
    public static final ArchiveConfig DEFAULT = new ArchiveConfig("", true);

    public ArchiveConfig(String hierarchy) {
        this(hierarchy, true);
    }

    public ArchiveConfig {
        if (hierarchy == null || hierarchy.isBlank()) {
            hierarchy = "";
        } else {
            hierarchy = hierarchy.trim();
            if ("none".equalsIgnoreCase(hierarchy)) {
                hierarchy = "";
            } else {
                hierarchy = hierarchy.replace('-', ',');
            }
            for (String component : hierarchy.split(",")) {
                switch (component.trim().toLowerCase()) {
                    case "phase", "major", "minor", "patch", "numeric-version" -> {
                    }
                    default -> throw new IllegalArgumentException(
                            "Unsupported archive hierarchy component: " + component
                                    + ". Expected phase, major, minor, patch, or numeric-version");
                }
            }
        }
    }
}
