package tij.changelogs.versioning.core;

import tij.changelogs.versioning.api.FormatRenderer;
import tij.changelogs.versioning.api.VersioningException;
import tij.changelogs.versioning.api.config.model.VersioningConfig;
import tij.changelogs.versioning.api.model.NumericVersion;
import tij.changelogs.versioning.api.model.VersionState;
import tij.changelogs.versioning.core.config.ConfigLoader;
import tij.changelogs.versioning.core.config.ConfigParseException;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;

public final class Main {
    public static void main(String[] args) {
        try {
            Arguments arguments = Arguments.parse(args);
            if (arguments.help) {
                System.out.println(Arguments.usage());
                return;
            }
            if (arguments.config == null) {
                throw new IllegalArgumentException("A configuration file is required");
            }
            VersioningService service = new VersioningService(Path.of(".").toAbsolutePath().normalize(),
                    loadConfiguration(arguments.config));
            VersionState state;
            if (arguments.command == null) {
                state = service.read();
            } else {
                state = switch (arguments.command) {
                    case "bump" -> service.bump(arguments.value);
                    case "release" -> service.release();
                    case "format" -> {
                        VersionState current = service.read();
                        System.out.println(FormatRenderer.render(current, arguments.value));
                        yield current;
                    }
                    case "string" -> {
                        VersionState current = service.read();
                        System.out.println(current.component(arguments.value));
                        yield current;
                    }
                    case "phase" -> service.phase(arguments.value, arguments.force);
                    case "set" -> service.set(arguments.phaseId,
                            new NumericVersion(arguments.major, arguments.minor, arguments.patch),
                            arguments.snapshot);
                    default -> throw new VersioningException("Unknown command: " + arguments.command);
                };
            }
            if (!"format".equals(arguments.command) && !"string".equals(arguments.command)) {
                System.out.println(FormatRenderer.render(state, "display"));
            }
        } catch (ConfigParseException | VersioningException | IOException | IllegalArgumentException e) {
            System.err.println("Error: " + e.getMessage());
            System.exit(1);
        }
    }

    private static VersioningConfig loadConfiguration(String path)
            throws ConfigParseException, IOException {
        try (InputStream input = new FileInputStream(path)) {
            return ConfigLoader.loadConfig(input);
        }
    }

    private static final class Arguments {
        String config;
        String command;
        String value;
        String phaseId;
        int major;
        int minor;
        int patch;
        boolean snapshot;
        boolean force;
        boolean help;

        static Arguments parse(String[] args) {
            Arguments result = new Arguments();
            for (int i = 0; i < args.length; i++) {
                switch (args[i]) {
                    case "--help", "-h" -> result.help = true;
                    case "--config" -> result.config = require(args, ++i, "--config");
                    case "--force" -> result.force = true;
                    case "--bump", "--format", "--phase", "--string" -> {
                        result.command = args[i].substring(2);
                        result.value = require(args, ++i, args[i]);
                    }
                    case "--release" -> result.command = "release";
                    case "--set" -> {
                        result.command = "set";
                        result.phaseId = require(args, ++i, "--set");
                        String[] version = require(args, ++i, "--set").split("\\.");
                        if (version.length != 3) throw new IllegalArgumentException("Invalid version");
                        result.major = Integer.parseInt(version[0]);
                        result.minor = Integer.parseInt(version[1]);
                        result.patch = Integer.parseInt(version[2]);
                        if (i + 1 < args.length && !args[i + 1].startsWith("--")) {
                            result.snapshot = Boolean.parseBoolean(args[++i]);
                        }
                    }
                    default -> {
                        if (args[i].startsWith("--") || result.config != null) {
                            throw new IllegalArgumentException("Unknown argument: " + args[i]);
                        }
                        result.config = args[i];
                    }
                }
            }
            return result;
        }

        static String require(String[] args, int index, String option) {
            if (index >= args.length) throw new IllegalArgumentException(option + " requires a value");
            return args[index];
        }

        static String usage() {
            return "VersioningTool CONFIG [--bump major|minor|patch | --release"
                    + " | --format display|file | --string phase|major|minor|patch|snapshot"
                    + " | --phase next|PHASE [--force]"
                    + " | --set PHASE major.minor.patch [snapshot]]";
        }
    }
}
