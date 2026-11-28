# Toolbox

This repository publishes two native command-line tools:

| Tool | Purpose | Documentation |
| --- | --- | --- |
| `ChangelogTool` | Cumulate XML patches, render Markdown changelogs, and archive releases. | [changelog-tool/README.md](changelog-tool/README.md) |
| `VersioningTool` | Read, calculate, format, and update configured project versions. | [versioning-tool/README.md](versioning-tool/README.md) |

## Requirements

- Java 25
- Maven
- GraalVM for native-image packaging

Build and test the complete toolbox with:

```bash
mvn clean test
```

The native executables are built by the two executable core modules:

```text
changelog-tool/changelog-tool-core/target/ChangelogTool.tool
versioning-tool/versioning-tool-core/target/VersioningTool.tool
```

Both tools receive configuration-driven behavior, so project-specific version
formats, phases, changelog categories, and archive layout remain in XML rather
than being hard-coded in the executables.

## Release workflow

The release workflow builds and publishes both tools:

- [`.github/workflows/release.yml`](.github/workflows/release.yml)
- [ChangelogTool documentation](changelog-tool/README.md)
- [VersioningTool documentation](versioning-tool/README.md)
