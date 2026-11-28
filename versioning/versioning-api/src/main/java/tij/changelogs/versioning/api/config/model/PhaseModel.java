package tij.changelogs.versioning.api.config.model;

/**
 * Represents a single phase in the versioning configuration.
 *
 * @param id the phase identifier
 * @param name the display name of the phase
 * @param nextPhaseId the id of the next phase (null if this is the last phase)
 * @param displayFormat the format string for display (e.g., "Alpha v1.0.0-SNAPSHOT")
 * @param fileFormat the format string for file names (e.g., "alpha-1.0.0-SNAPSHOT")
 */
public record PhaseModel(
        String id,
        String name,
        String nextPhaseId,
        String displayFormat,
        String fileFormat,
        FormatTemplate displayTemplate,
        FormatTemplate fileTemplate
) {
    public PhaseModel(String id, String name, String nextPhaseId, String displayFormat, String fileFormat) {
        this(id, name, nextPhaseId, displayFormat, fileFormat,
                FormatTemplate.literal(displayFormat), FormatTemplate.literal(fileFormat));
    }

    /**
     * Checks if this phase has a next phase.
     *
     * @return true if nextPhaseId is not null
     */
    public boolean hasNextPhase() {
        return nextPhaseId != null;
    }
}
