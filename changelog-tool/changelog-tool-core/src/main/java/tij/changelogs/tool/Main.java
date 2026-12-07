package tij.changelogs.tool;

import tij.changelogs.config.Config;
import tij.changelogs.config.ConfigSystem;

import java.nio.file.Path;
import java.util.Arrays;

public final class Main {
    private Main() {}

    public static void main(String[] args) {
        if (args == null || args.length < 1) {
            throw new IllegalArgumentException(usage());
        }

        String command = args[0];
        String[] commandArgs = Arrays.copyOfRange(args, 1, args.length);
        switch (command) {
            case "--cumulate" -> tij.changelogs.patches.Main.main(commandArgs);
            case "--markdown" -> tij.changelogs.markdown.Main.main(commandArgs);
            case "--archive" -> tij.changelogs.archive.Main.main(commandArgs);
            case "--path" -> printPaths(commandArgs);
            case "--help", "-h" -> System.out.println(usage());
            default -> throw new IllegalArgumentException("Unknown command: " + command + "\n" + usage());
        }
    }

    private static void printPaths(String[] args) {
        if (args.length != 2) {
            throw new IllegalArgumentException("--path requires a path key and configuration file path");
        }

        Config config = ConfigSystem.load(Path.of(args[1]));
        var paths = config.paths();
        Path path = switch (args[0]) {
            case "dir.patches" -> paths.patchesDir();
            case "dir.patches.cumulated" -> paths.cumulatedDir();
            case "dir.archive" -> paths.archiveDir();
            case "changelog" -> paths.changelogFile();
            default -> throw new IllegalArgumentException(
                    "Unknown path key: " + args[0]
                            + "\nSupported keys: dir.patches, dir.patches.cumulated, dir.archive, changelog"
            );
        };
        System.out.println(path);
    }

    private static String usage() {
        return "ChangelogTool <command> <config.xml> --numeric-version=major.minor.patch [--phase=name]\n"
                + "Commands:\n"
                + "  --cumulate  Build the cumulative changelog XML\n"
                + "  --markdown  Build Markdown using the supplied version\n"
                + "  --archive   Archive using the supplied version\n"
                + "  --path      Print one configured path: --path <key> <config.xml>\n"
                + "              Keys: dir.patches, dir.patches.cumulated, dir.archive, changelog\n";
    }
}
