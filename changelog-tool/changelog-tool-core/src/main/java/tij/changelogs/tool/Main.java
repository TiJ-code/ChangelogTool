package tij.changelogs.tool;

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
            case "--help", "-h" -> System.out.println(usage());
            default -> throw new IllegalArgumentException("Unknown command: " + command + "\n" + usage());
        }
    }

    private static String usage() {
        return "ChangelogTool <command> <config.xml> --numeric-version=major.minor.patch [--phase=name]\n"
                + "Commands:\n"
                + "  --cumulate  Build the cumulative changelog XML\n"
                + "  --markdown  Build Markdown using the supplied version\n"
                + "  --archive   Archive using the supplied version\n";
    }
}
