package tij.changelogs.archive;

import tij.changelogs.config.Config;
import tij.changelogs.config.ConfigSystem;
import tij.changelogs.config.model.ArchiveConfig;
import tij.changelogs.config.model.PathConfig;
import tij.changelogs.versioning.api.config.model.PhaseModel;
import tij.changelogs.versioning.api.model.NumericVersion;
import tij.changelogs.versioning.api.model.VersionState;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

public final class Main {
    private Main() {}

    public static void main(String[] args) {
        try {
            Options options = parse(args);
            Config config = ConfigSystem.load(options.config());
            PhaseModel phase = new PhaseModel(options.phase(), options.phase(), null, "", "");
            archive(config, new VersionState(phase, options.numericVersion(), false));
        } catch (Exception e) {
            throw new RuntimeException("Could not archive cumulated changelog", e);
        }
    }

    private static Options parse(String[] args) {
        Path config = null;
        NumericVersion numericVersion = null;
        String phase = "release";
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

    private record Options(Path config, NumericVersion numericVersion, String phase) {}

    private static void archive(Config config, VersionState state) throws Exception {
        File[] files = findCumulatedFiles(config);
        File xml = findSingle(files, ".xml");
        File md = findSingle(files, ".md");
        Path outputDirectory = archiveDirectory(state, config);
        Files.createDirectories(outputDirectory);
        move(xml, outputDirectory);
        move(md, outputDirectory);
    }

    static Path archiveDirectory(VersionState state) {
        return archiveDirectory(state, ArchiveConfig.DEFAULT);
    }

    static Path archiveDirectory(VersionState state, ArchiveConfig archiveConfig) {
        return archiveDirectory(state, PathConfig.DEFAULT.archiveDir(), archiveConfig);
    }

    static Path archiveDirectory(VersionState state, Config config) {
        return archiveDirectory(state, config.paths().archiveDir(), config.archiveConfig());
    }

    private static Path archiveDirectory(
            VersionState state,
            Path archiveRoot,
            ArchiveConfig archiveConfig
    ) {
        Path directory = archiveRoot;
        String hierarchy = archiveConfig.hierarchy();
        if (hierarchy.isBlank()) {
            return archiveConfig.appendNumericVersionDirectory()
                    ? directory.resolve(safePathPart(state.numericVersion()))
                    : directory;
        }
        for (String component : hierarchy.split(",")) {
            directory = directory.resolve(safePathPart(state.component(component.trim())));
        }
        return archiveConfig.appendNumericVersionDirectory()
                ? directory.resolve(safePathPart(state.numericVersion()))
                : directory;
    }

    private static File[] findCumulatedFiles(Config config) {
        File[] files = config.paths().cumulatedDir().toFile().listFiles(File::isFile);
        if (files == null || files.length == 0) {
            throw new IllegalStateException("No cumulated files in " + config.paths().cumulatedDir().toAbsolutePath());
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
