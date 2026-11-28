package tij.changelogs.versioning.api.config.model;

import java.util.regex.Pattern;

public record VersioningRule(String name, Pattern filenameRegex, Pattern versionRegex, String rootFile) {
    public VersioningRule(String name, String filenameRegex, String versionRegex, String rootFile) {
        this(name, Pattern.compile(filenameRegex), Pattern.compile(versionRegex), rootFile);
    }

    public boolean matches(String path) {
        return filenameRegex.matcher(path).matches();
    }
}
