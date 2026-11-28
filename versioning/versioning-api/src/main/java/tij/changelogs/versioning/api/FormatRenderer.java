package tij.changelogs.versioning.api;

import tij.changelogs.versioning.api.config.ConfigConstants;
import tij.changelogs.versioning.api.config.model.PhaseModel;
import tij.changelogs.versioning.api.model.VersionState;

public final class FormatRenderer {
    private FormatRenderer() {
    }

    public static String render(VersionState state, String type) {
        PhaseModel phase = state.phase();
        return (ConfigConstants.FORMAT_TYPE__FILE.equals(type)
                ? phase.fileTemplate() : phase.displayTemplate()).render(state);
    }
}
