package tij.changelogs.versioning.api.config.model;

import java.util.regex.Pattern;

public record VersioningRule(
        String name,
        Pattern filenameRegex,
        Pattern versionRegex,
        String xPath,
        String rootFile
) {
    public VersioningRule {
        if (versionRegex == null && xPath == null) {
            throw new IllegalArgumentException("Version rule must define either regex or xpath");
        }

        if (versionRegex != null && versionRegex.matcher("").groupCount() != 1) {
            throw new IllegalArgumentException("Version regex must have exactly one group");
        }
    }

    public VersioningRule(
            String name,
            String filenameRegex,
            String versionRegex,
            String xpath,
            String rootFile) {
        this(
                name,
                Pattern.compile(filenameRegex),
                versionRegex == null ? null : Pattern.compile(versionRegex),
                xpath,
                rootFile
        );
    }

    public boolean matches(String path) {
        return filenameRegex.matcher(path).matches();
    }

    public boolean useXPath() {
        return xPath != null;
    }
}
