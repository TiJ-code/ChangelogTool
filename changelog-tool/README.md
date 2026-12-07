# ChangelogTool

ChangelogTool is the changelog executable in the toolbox. It collects XML
patches, builds cumulative changelogs, renders Markdown, and archives releases.
Version changes are performed by the companion VersioningTool.

The project is configuration-driven. Project-specific details such as version files, version formats, phases, components, categories, topics, and breaking-change levels belong in the XML configuration rather than in Java code.

## Versioning policy

The project follows the [Semantic Versioning 2.0.0](https://semver.org/) standard for stable releases, starting with `1.0.0`.

For versions at or above `1.0.0`:

- A major version indicates incompatible or breaking changes.
- A minor version adds backward-compatible functionality.
- A patch version contains backward-compatible fixes.

Before `1.0.0`, the public API and behavior are not considered stable. Breaking changes may occur in minor increments, and compatibility with earlier pre-`1.0.0` versions is not guaranteed. Reaching `1.0.0` establishes the first stable compatibility baseline.

## Requirements

- Java 25
- Maven
- GraalVM for building the native command-line tools

The repository is configured for Java 25 in the root `pom.xml`. The release workflow uses GraalVM Java 25.

## Project structure

| Module | Purpose |
| --- | --- |
| `changelog-tool-config-parser` | Loads and validates versioned XML configuration files. |
| `changelog-tool-xml-model` | Shared XML changelog model: patches, topics, components, categories, breaking changes, and entries. |
| `versioning-tool/versioning-tool-api` | Versioning contracts and immutable version models used by the toolbox. |
| `changelog-tool/changelog-tool-patches` | Parses patch files and combines them into `changelogs/cumulated/cumulated.xml`. |
| `changelog-tool/changelog-tool-markdown` | Converts the cumulative XML changelog into Markdown and publishes `changelogs/CHANGELOG.md`. |
| `versioning-tool/versioning-tool-core` | VersioningTool implementation and executable. |
| `changelog-tool/changelog-tool-archiver` | Moves the generated XML and Markdown changelogs into version- and phase-aware archive directories. |


## Configuration

The tools receive one configuration file path. The repository's main example is:

```text
changelog_config.xml
```

A configuration contains these main sections:

```xml
<config version="1">
    <options>
        <option name="path.dir.patches" value="changelogs/patches"/>
        <option name="path.dir.patches.cumulated" value="changelogs/cumulated"/>
        <option name="path.dir.archive" value="changelogs/archive"/>
        <option name="path.changelog" value="changelogs/CHANGELOG.md"/>
    </options>
    <versioning>...</versioning>
    <archive hierarchy="major"/>
    <categories>...</categories>
    <components>...</components>
    <topics>...</topics>
    <breaking.changes>...</breaking.changes>
</config>
```

The path options are optional. If omitted, the defaults shown above are used.
Relative paths are resolved from the process working directory.

### Version sources

Version sources identify files and the text to replace. The rules are generic; there is no Maven-specific Java implementation.

```xml
<versioning>
    <rule name="maven">
        <filename regex=".*/?pom\.xml"/>
        <version regex="&lt;version&gt;([^&lt;]+)&lt;/version&gt;"/>
    </rule>
</versioning>
```

The filename regex decides which files are sources. The version regex must contain one capture group containing the version value. Multiple matching sources must contain the same version.

### Phases and formatters

Phases define how versions are represented and how phase transitions work:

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

The `initial` phase is the development channel entered after a numeric increment. `SNAPSHOT` is separate: it is the unreleased state within that channel, represented by `{#snapshot}`. The repository's own configuration uses only a `release` channel; projects can define additional channels such as `prealpha`, `alpha`, `beta`, and `ea` in their own configuration.

For example, the configuration above produces this lifecycle:

```text
alpha-0.1.0-SNAPSHOT
    --release
alpha-0.1.0
    --bump patch
alpha-0.1.1-SNAPSHOT
    --release
alpha-0.1.1
    --phase next
beta-1.0.0-SNAPSHOT
```

The numeric operation and snapshot state are separate internally. Numeric increments always create a snapshot, while `--release` clears the snapshot state without changing the numeric version. A phase-entry event can reset the numeric version when promoting from one development channel to another.

The phase definitions are still ordinary configuration:

```xml
<phases initial="alpha">
    <phase name="alpha">
        <next>release</next>
        <formatter>{#numeric_version}-alpha</formatter>
    </phase>
    <phase name="release">
        <next>alpha</next>
        <formatter>{#numeric_version}</formatter>
    </phase>
</phases>
```

Supported formatter variables include:

```text
{#major}
{#minor}
{#patch}
{#numeric_version}
{#phase}
{#prefix}
{#suffix}
{#snapshot}
```

Phase names are configuration data. The Java implementation does not contain special cases for names such as `alpha`, `release`, or `SNAPSHOT`.

#### Development channels and snapshot state

A phase represents a development channel. Snapshot state is separate and means that the current version is still being developed. This allows a project to develop many numeric versions within one channel:

```text
alpha-1.1.0-SNAPSHOT
    --release
alpha-1.1.0
    --bump patch
alpha-1.1.1-SNAPSHOT
    --release
alpha-1.1.1
    --bump minor
alpha-1.2.0-SNAPSHOT
```

The corresponding project configuration can be:

```xml
<phases initial="alpha">
    <phase name="prealpha">
        <next>alpha</next>
        <formatter>prealpha-{#numeric_version}{#snapshot}</formatter>
    </phase>

    <phase name="alpha">
        <next>beta</next>
        <formatter>alpha-{#numeric_version}{#snapshot}</formatter>
    </phase>

    <phase name="beta">
        <next>ea</next>
        <formatter>beta-{#numeric_version}{#snapshot}</formatter>
        <events>
            <event on="phase_entered">
                <major>1</major>
                <minor>0</minor>
                <patch>0</patch>
            </event>
        </events>
    </phase>

    <phase name="ea">
        <next>release</next>
        <formatter>ea-{#numeric_version}{#snapshot}</formatter>
    </phase>

    <phase name="release">
        <next>prealpha</next>
        <formatter>{#numeric_version}{#snapshot}</formatter>
    </phase>
</phases>
```

The promotion workflow is then:

```text
alpha-1.28.2
    --phase next
beta-1.0.0-SNAPSHOT
    --release
beta-1.0.0
    --bump patch
beta-1.0.1-SNAPSHOT
```

The `<event on="phase_entered">` values reset the numeric version when entering a new channel. Without such an event, the numeric version is preserved during the phase transition.

The repository's own `config_changelog_tool.xml` intentionally uses only a generic `release` phase. Projects using this tool can define their own development channels in their own configuration file.

### Components and topics

Components define the chapters of a changelog:

```xml
<components>
    <component id="dungeon" name="Dungeon"/>
    <component id="player" name="Player"/>
    <component id="enemy" name="Enemy"/>
</components>
```

Topics define which components appear in a generated view:

```xml
<topics>
    <topic name="Gameplay">
        <component-ref ref="dungeon"/>
        <component-ref ref="player"/>
        <component-ref ref="enemy"/>
    </topic>

    <topic name="Technical">
        <component-ref ref="dungeon"/>
        <component-ref ref="player"/>
        <component-ref ref="enemy"/>
    </topic>
</topics>
```

At present, topics are generated as views over the cumulative component data. The current patch format does not yet attach different descriptions for the same component to different topics; topic-specific patch content requires extending the patch schema and XML model with topic blocks.

## Patch format

Create patch files under:

```text
changelogs/patches/
```

The stable patch format is version 1:

```xml
<?xml version="1.0" encoding="utf-8"?>
<patch version="1">
    <topic name="default">
        <component ref="dungeon">
            <category name="refactorings">
                <entry>Dungeon generation was redesigned.</entry>
            </category>
        </component>
    </topic>
</patch>
```

Available component references and category names must exist in the configuration. Breaking changes are represented inside a category:

```xml
<breaking severity="major">
    <entry>The public dungeon-generation API changed.</entry>
</breaking>
```

The patch template is available at
[patch.template.xml](changelog-tool-patches/src/main/resources/patch.template.xml).

## Tools

Maven builds two native tools:

```text
ChangelogTool
VersioningTool
```

The tools are also available as module applications during development.

### 1. VersioningTool

The versioning tool reads all configured version sources, verifies that they agree, calculates a new immutable version, creates a complete change set, and only then applies the file changes.

Usage:

```bash
./VersioningTool.tool <config> --release
./VersioningTool.tool <config> --bump major
./VersioningTool.tool <config> --bump minor
./VersioningTool.tool <config> --bump patch
./VersioningTool.tool <config> --phase <phase-name>
./VersioningTool.tool <config> --phase next
./VersioningTool.tool <config> --string phase
```

Examples:

```bash
CONFIG=changelog_config.xml

./VersioningTool.tool "$CONFIG" --release
./VersioningTool "$CONFIG" --bump patch
./VersioningTool.tool "$CONFIG" --phase next
./VersioningTool.tool "$CONFIG" --phase alpha
```

`--release` clears the snapshot state without changing the numeric version. `--bump` changes the numeric version, marks it as a snapshot, and enters the configured initial phase. `--phase` sets a configured development channel explicitly. `--phase next` follows the current channel's configured `<next>` value. `--string` prints one derived component (`phase`, `major`, `minor`, `patch`, or `snapshot`).

The tool fails before writing anything if no source is found, a source cannot be parsed, or matching sources contain different versions.

### 2. ChangelogTool

The `--cumulate` command reads all XML files in the configured patch directory, validates their component/category references, combines their contents, and writes `cumulated.xml` in the configured cumulative directory. By default, these paths are:

```text
changelogs/cumulated/cumulated.xml
```

The unified changelog executable dispatches the three changelog operations:

```bash
./ChangelogTool.tool --cumulate <config>
./ChangelogTool.tool --markdown <config>
./ChangelogTool.tool --archive <config>
```

Use `--path <key> <config>` to print one effective configured path (including
defaults), which scripts can consume without duplicating it. Supported keys are
`dir.patches`, `dir.patches.cumulated`, `dir.archive`, and `changelog`:

```bash
./ChangelogTool --path dir.patches changelog_config.xml
```

Example:

```bash
./ChangelogTool --cumulate changelog_config.xml
```

After successful cumulation, the current implementation removes the processed patch files from `changelogs/patches`. Commit or back up patches before running this command if they need to be retained independently.

#### Markdown generation

The Markdown tool reads the cumulative XML file, creates a Markdown sibling, and copies it to the configured changelog path. By default, these paths are:

```text
changelogs/cumulated/<version>_cumulated.xml
changelogs/cumulated/<version>_cumulated.md
changelogs/CHANGELOG.md
```

The version is currently read from the root `pom.xml`. Usage:

```bash
./ChangelogTool.tool --markdown <config>
```

Example:

```bash
./ChangelogTool --markdown changelog_config.xml
```

Topics with content are rendered as sections. A topic named `default` is rendered without a topic heading; other topics are rendered as headings.

#### Archiving

The archive tool requires the configuration because it uses the configured formatter to determine the version and phase from the generated filename.

Archive hierarchy is optional. Configure a comma-separated sequence of
versioning components in the root configuration:

```xml
<config version="1">
    <archive hierarchy="phase,major,patch,minor"/>
    ...
</config>
```

For a release with phase `release` and version `1.2.3`,
`hierarchy="phase,major,patch,minor"` archives files as:

Each archived version is placed in its own final directory below the configured
archive directory and hierarchy:

```text
changelogs/archive/
    release/
        1/
            3/
                2/
                    1.2.3_cumulated.xml
                    1.2.3_cumulated.md
```

The available symbols are `phase`, `major`, `minor`, `patch`, and `snapshot`;
they may be used in any order and repeated values are ignored.

Usage:

```bash
./ChangelogTool.tool --archive <config>
```

For one or zero configured phases, files are archived directly by version:

```text
changelogs/archive/
    0.4.0/
        0.4.0_cumulated.xml
        0.4.0_cumulated.md
```

For multiple configured phases, the phase becomes the first directory:

```text
changelogs/archive/
    alpha/
        1.7.0/
            1.7.0-alpha_cumulated.xml
            1.7.0-alpha_cumulated.md
    release/
        1.1.0/
            1.1.0_cumulated.xml
            1.1.0_cumulated.md
```

The archiver requires exactly one XML and one Markdown file in `changelogs/cumulated`. It refuses to archive a multi-phase version if its phase cannot be identified.

## Complete local workflow

From a clean project checkout, the normal workflow is:

```bash
CONFIG=changelog_config.xml

# 1. Add one or more files to changelogs/patches/

# 2. Update version files
./VersioningTool.tool "$CONFIG" --bump patch

# 3. Cumulate and remove processed patch files
./ChangelogTool --cumulate "$CONFIG"

# 4. Render and publish the Markdown changelog
./ChangelogTool --markdown "$CONFIG" --numeric-version=1.0.1

# 5. Move XML and Markdown into the archive
./ChangelogTool --archive "$CONFIG" --numeric-version=1.0.1
```

To release the current snapshot without changing its numeric version:

```bash
./VersioningTool.tool "$CONFIG" --release
```

For a custom phase transition, use:

```bash
./VersioningTool.tool "$CONFIG" --phase next
```

## Building

Build all modules and native tools with:

```bash
mvn clean package
```

The native executables are produced under `changelog-tool/changelog-tool-core/target` and
`versioning-tool`. The release workflow copies both to the
repository root before publishing.

Run tests with:

```bash
mvn test
```

## Release workflow

The GitHub Actions workflow is [`.github/workflows/release.yml`](../.github/workflows/release.yml). It:

1. Checks out `main`.
2. Installs GraalVM Java 25.
3. Builds the JARs and native tools.
4. Copies and makes the tools executable.
5. Updates the project version.
6. Generates and renders the changelog.
7. Archives the generated changelog.
8. Commits the release changes and creates a `releases/<version>` tag.
9. Publishes a GitHub release using `changelogs/CHANGELOG.md` as its body.

The workflow uses the same lifecycle commands documented above. The configuration path must point to the repository configuration file:

```text
changelog_config.xml
```

The release workflow invokes `VersioningTool` for version changes and
`ChangelogTool` with `--cumulate`, `--markdown`, and `--archive`.

## Prepare-next-phase workflow

The GitHub Actions workflow [`.github/workflows/commit.yml`](../.github/workflows/commit.yml) prepares the next development version manually. It accepts `patch`, `minor`, or `major`, downloads the latest versioning tool, and runs the equivalent of:

```bash
CONFIG=changelog_config.xml
./VersioningTool.tool "$CONFIG" --bump patch
```

The bump operation already marks the new version as a snapshot, so no separate suffix or snapshot command is needed. For the repository's single `release` channel, the workflow produces:

```text
1.0.0
    --bump patch
1.0.1-SNAPSHOT
```

## Development notes

- Keep project-specific version behavior in `config.v1.xsd`-validated configuration.
- Keep shared version values in `versioning-api` rather than coupling other modules to the versioning CLI.
- Add new version source formats through configuration where possible.
- Treat `changelogs/cumulated` as a working directory and `changelogs/archive` as the historical output.
- Patch files are intentionally short-lived in the current cumulation workflow because successful processing deletes them.
