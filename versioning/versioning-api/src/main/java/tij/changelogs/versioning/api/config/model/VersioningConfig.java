package tij.changelogs.versioning.api.config.model;

import tij.changelogs.versioning.api.config.model.PhaseModel;

import java.util.List;
import java.util.Map;

/**
 * The complete versioning configuration.
 *
 * @param version the configuration version
 * @param initialPhaseId the id of the initial phase
 * @param phases map of phase id to PhaseModel
 */
public record VersioningConfig(
        int version,
        String initialPhaseId,
        Map<String, PhaseModel> phases,
        List<VersioningRule> versioningRules
) {
    public VersioningConfig(int version, String initialPhaseId, Map<String, PhaseModel> phases) {
        this(version, initialPhaseId, phases, List.of());
    }

    /**
     * Gets the initial phase.
     *
     * @return the initial PhaseModel
     */
    public PhaseModel getInitialPhase() {
        return phases.get(initialPhaseId);
    }

    /**
     * Gets a phase by id.
     *
     * @param phaseId the phase id
     * @return the PhaseModel, or null if not found
     */
    public PhaseModel getPhase(String phaseId) {
        return phases.get(phaseId);
    }

    /**
     * Gets the number of phases defined.
     *
     * @return the number of phases
     */
    public int getPhaseCount() {
        return phases.size();
    }

    public List<VersioningRule> rules() {
        return versioningRules;
    }
}
