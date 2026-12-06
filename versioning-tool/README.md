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
./VersioningTool config.xml --bump minor
./VersioningTool config.xml --phase <phase-id>
./VersioningTool config.xml --phase next
./VersioningTool config.xml --format file
./VersioningTool config.xml --string phase
./VersioningTool config.xml --set beta 2.0.0 true
```

Commands:

| Command | Behavior |
| --- | --- |
| *(none)* | Read and display the current version. |
| `--release` | Clear the snapshot marker without changing the phase or numeric version. |
| `--bump major\|minor\|patch` | Increment a numeric component, keep the current phase, and mark the result as a snapshot. |
| `--phase PHASE` | Enter a configured phase at `1.0.0-SNAPSHOT`. Requires `--force` unless `PHASE` is the current phase's `<next>`. |
| `--phase next` | Enter the current phase's configured `<next>` phase at `1.0.0-SNAPSHOT`. |
| `--format display\|file` | Print the current version rendered with the given format type. |
| `--string phase\|major\|minor\|patch\|numeric-version\|snapshot` | Print one derived version component. |
| `--set PHASE major.minor.patch [true\|false]` | Set the complete version state explicitly. The optional flag sets the snapshot marker. |
| `--force` | Allow `--phase` to enter a phase that is not the configured next phase. |

`--help` or `-h` prints command usage.

Every write persists the phase, so the phase survives later reads. For example,
`--phase next` writes `beta-1.0.0-SNAPSHOT` when the file format is
`{#id}-{#numeric-version}[-{!#snapshot}]`.

## Configuration

The repository example configuration is `versioning-tool/versioning_config.xml`.
VersioningTool reads configuration from the filesystem and does not fall back
to a bundled classpath configuration.

The configuration is a `<config version="1">` document validated against
`versioning-tool-core/src/main/resources/config.xsd`.

Version sources are declared in `<rules>`. A `<filename regex>` selects files
and a `<version>` element locates the version, either with an XPath or a regex
containing one capture group. Rules may name a `root` file when several files
match; the root's value is used as the source. Every matching file is updated
on write.

```xml
<rules>
    <rule name="maven" root="pom.xml">
        <filename regex="^pom\.xml$"/>
        <version xpath="/project/version"/>
    </rule>
</rules>
```

Phases define transitions and formats. `initialId` names the phase used when
no phase prefix can be recognized in the source. Each phase has a `<next id>`
(empty when terminal) and `display` and `file` formats:

```xml
<phases initialId="alpha">
    <phase id="alpha">
        <name>Alpha</name>
        <next id="beta"/>
        <formats>
            <format type="display"><text>{#id} {#numeric-version}[ {!#snapshot}]</text></format>
            <format type="file"><text>{#id}-{#numeric-version}[-{!#snapshot}]</text></format>
        </formats>
    </phase>
    <phase id="beta">
        <name>Beta</name>
        <next/>
        <formats>
            <format type="display"><text>{#id} {#numeric-version}[ {!#snapshot}]</text></format>
            <format type="file"><text>{#id}-{#numeric-version}[-{!#snapshot}]</text></format>
        </formats>
    </phase>
</phases>
```

Format variables: `{#id}` (phase id), `{#numeric-version}`, and `{#snapshot}`
(`SNAPSHOT` when set). A `[...]` capture group is optional: it is emitted only
when the variable marked with `!` inside it (for example `{!#snapshot}`) has a
value. Otherwise the whole group, including its literal text, is omitted.

When reading, the file value is matched exactly against each phase's `file`
format, both with and without snapshot. If none matches, such as a plain
`1.2.0` file, the value is treated as the `initialId` phase.

## Development

The API is in `versioning-tool/versioning-tool-api`; implementation and the
native entry point are in `versioning-tool/versioning-tool-core`.

Run all tests from the repository root:

```bash
mvn clean test
```
