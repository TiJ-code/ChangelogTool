package tij.changelogs.archive;

import tij.changelogs.config.Config;
import tij.changelogs.config.ConfigConstants;
import tij.changelogs.config.ConfigSystem;
import tij.changelogs.config.model.ArchiveConfig;
import tij.changelogs.versioning.api.model.VersionState;
import tij.changelogs.versioning.core.VersioningService;
import tij.changelogs.versioning.core.config.ConfigLoader;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

public final class Main {
    private Main() {}

    public static void main(String[] args) {
        if (args == null || args.length != 1) {
            throw new IllegalArgumentException("Usage: archiver <configuration-file>");
        }

        try {
            Config config = ConfigSystem.load(Path.of(args[0]));
            try (var input = Files.newInputStream(Path.of(args[0]))) {
                var versioning = ConfigLoader.loadConfig(input);
                VersionState state = new VersioningService(
                        Path.of(".").toAbsolutePath().normalize(), versioning).read();
                archive(config, state);
            }
        } catch (Exception e) {
            throw new RuntimeException("Could not archive cumulated changelog", e);
        }
    }

    private static void archive(Config config, VersionState state) throws Exception {
        File[] files = findCumulatedFiles();
        File xml = findSingle(files, ".xml");
        File md = findSingle(files, ".md");
        Path outputDirectory = archiveDirectory(state, config.archiveConfig());
        Files.createDirectories(outputDirectory);
        move(xml, outputDirectory);
        move(md, outputDirectory);
    }

    static Path archiveDirectory(VersionState state) {
        return archiveDirectory(state, ArchiveConfig.DEFAULT);
    }

    static Path archiveDirectory(
            VersionState state,
            ArchiveConfig archiveConfig
    ) {
        Path directory = ConfigConstants.ARCHIVE_DIR.toPath();
        String hierarchy = archiveConfig.hierarchy();
        if (hierarchy.isBlank()) {
            return directory.resolve(safePathPart(state.numericVersion()));
        }
        for (String component : hierarchy.split(",")) {
            directory = directory.resolve(safePathPart(state.component(component.trim())));
        }
        return directory;
    }

    private static File[] findCumulatedFiles() {
        File[] files = ConfigConstants.CUMULATED_DIR.listFiles(File::isFile);
        if (files == null || files.length == 0) {
            throw new IllegalStateException("No cumulated files in " + ConfigConstants.CUMULATED_DIR.getAbsolutePath());
        }
        return files;
    }

    private static File findSingle(File[] files, String extension) {
        List<File> matches = java.util.Arrays.stream(files)
                .filter(file -> file.getName().toLowerCase().endsWith(extension))
                .toList();
        if (matches.size() != 1) {
            throw new IllegalStateException("Expected exactly one " + extension + " cumulated file, found " + matches.size());
        }
        return matches.getFirst();
    }

    static String versionPart(String filename) {
        String base = strip(filename);
        return base.endsWith("_cumulated")
                ? base.substring(0, base.length() - "_cumulated".length())
                : base;
    }

    static String strip(String filename) {
        int index = filename.lastIndexOf('.');
        return index < 0 ? filename : filename.substring(0, index);
    }

    private static String safePathPart(String value) {
        if (value == null || value.isBlank() || value.equals(".") || value.equals("..")
                || value.contains("/") || value.contains("\\")) {
            throw new IllegalArgumentException("Invalid archive path part: " + value);
        }
        return value;
    }

    private static void move(File source, Path targetDirectory) throws Exception {
        Files.move(source.toPath(), targetDirectory.resolve(source.getName()), StandardCopyOption.ATOMIC_MOVE);
    }
}
