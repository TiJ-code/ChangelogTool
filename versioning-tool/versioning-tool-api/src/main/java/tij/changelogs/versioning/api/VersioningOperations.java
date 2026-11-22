package tij.changelogs.versioning.api;

import tij.changelogs.versioning.api.model.NumericVersion;
import tij.changelogs.versioning.api.model.VersionState;

import java.io.IOException;

public interface VersioningOperations {
    VersionState read() throws IOException, VersioningException;

    void write(VersionState state) throws IOException, VersioningException;

    VersionState bump(String component) throws IOException, VersioningException;

    VersionState release() throws IOException, VersioningException;

    VersionState set(String phaseId, NumericVersion version, boolean snapshot)
            throws IOException, VersioningException;

    VersionState phase(String target, boolean force) throws IOException, VersioningException;
}
