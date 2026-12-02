package tij.changelogs.config.model;

import java.nio.file.Path;

public record PathConfig(
        Path patchesDir,
        Path cumulatedDir,
        Path archiveDir,
        Path changelogFile
) {
    public static final PathConfig DEFAULT = new PathConfig(
            Path.of("changelogs/patches"),
            Path.of("changelogs/cumulated"),
            Path.of("changelogs/archive"),
            Path.of("changelogs/CHANGELOG.md")
    );
}
