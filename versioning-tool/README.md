# VersioningTool

VersioningTool is the version-management executable in the toolbox. It reads
configured version sources, verifies that matching files agree, calculates
version changes, and applies coordinated updates.

## Requirements

- Java 25 to build
- GraalVM to build the native executable
- A configuration XML file describing version sources and phases

The executable is produced at:

```text
versioning-tool/versioning-tool-core/target/VersioningTool
```

## Usage

The configuration path may be positional or supplied with `--config`:

```bash
./VersioningTool <config.xml> <command>
./VersioningTool --config <config.xml> <command>
```

Examples:

```bash
./VersioningTool config.xml
./VersioningTool config.xml --release
./VersioningTool config.xml --bump major
./VersioningTool config.xml --bump minor
./VersioningTool config.xml --bump patch
./VersioningTool config.xml --phase alpha
./VersioningTool config.xml --phase next
./VersioningTool config.xml --string phase
./VersioningTool config.xml --string numeric-version
```

Commands:

| Command | Behavior |
| --- | --- |
| *(none)* | Read and display the current version. |
| `--release` | Clear snapshot state without changing the numeric version. |
| `--bump major\|minor\|patch` | Increment a numeric component, mark the result as a snapshot, and enter the configured initial phase. |
| `--phase PHASE` | Enter a configured phase. |
| `--phase next` | Follow the current phase's configured `<next>` phase. |
| `--format display\|file` | Render the current version using a configured formatter. |
| `--string phase\|major\|minor\|patch\|snapshot` | Print one derived version component. |
| `--set PHASE major.minor.patch [snapshot]` | Set the complete version state explicitly. |
| `--force` | Allow a forced phase operation where supported. |

`--help` or `-h` prints command usage.

## Configuration

The repository example configuration is `versioning-tool/versioning_config.xml`.
VersioningTool reads configuration from the filesystem and does not fall back
to a bundled classpath configuration.

Version sources are declared with rules. A filename regular expression selects
files and the version regular expression must contain one capture group:

```xml
<versioning>
    <rule name="maven">
        <filename regex=".*/?pom\.xml"/>
        <version regex="&lt;version&gt;([^&lt;]+)&lt;/version&gt;"/>
    </rule>
</versioning>
```

All matching sources must contain the same version. The tool fails before
writing if a source cannot be parsed, no source is found, or versions disagree.

Phases define display/file formatting and transitions:

```xml
<phases initial="alpha">
    <phase name="alpha">
        <next>beta</next>
        <formatter>alpha-{#numeric_version}{#snapshot}</formatter>
    </phase>
    <phase name="beta">
        <next>release</next>
        <formatter>beta-{#numeric_version}{#snapshot}</formatter>
    </phase>
    <phase name="release">
        <next>alpha</next>
        <formatter>{#numeric_version}{#snapshot}</formatter>
    </phase>
</phases>
```

Supported formatter variables include `{#major}`, `{#minor}`, `{#patch}`,
`{#numeric_version}`, `{#phase}`, `{#prefix}`, `{#suffix}`, and `{#snapshot}`.
The numeric version and snapshot state are independent: bumps create snapshots,
while `--release` clears the snapshot marker.

## Development

The API is in `versioning-tool/versioning-tool-api`; implementation and the
native entry point are in `versioning-tool/versioning-tool-core`.

Run all tests from the repository root:

```bash
mvn clean test
```
