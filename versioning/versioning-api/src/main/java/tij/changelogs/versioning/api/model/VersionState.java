package tij.changelogs.versioning.api.model;

import tij.changelogs.versioning.api.config.model.PhaseModel;

public record VersionState(PhaseModel phase, NumericVersion numeric, boolean snapshot) {
    public String numericVersion() {
        return numeric.toString();
    }

    public String value() {
        return numeric + (snapshot ? "-SNAPSHOT" : "");
    }
}
