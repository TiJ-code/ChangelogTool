# ChangelogTool

ChangelogTool is the changelog executable in the toolbox. It collects XML
patches, builds cumulative changelogs, renders Markdown, and archives releases.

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
| `changelog-tool/changelog-tool-patches` | Parses patch files and combines them into `changelogs/cumulated/cumulated.xml`. |
| `changelog-tool/changelog-tool-markdown` | Converts the cumulative XML changelog into Markdown and publishes `changelogs/CHANGELOG.md`. |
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

### Phase formatters

The archiver uses the configured phase formatter to identify the phase and
numeric version represented by generated changelog filenames. Phase
configuration is only needed when archiving; ChangelogTool does not update
version sources or perform version bumps.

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

## ChangelogTool

The ChangelogTool executable is also available as a module application during
development.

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

Supply the numeric version when generating Markdown:

```bash
./ChangelogTool --markdown <config> --numeric-version=major.minor.patch [--phase=name]
```

Example:

```bash
./ChangelogTool --markdown changelog_config.xml --numeric-version=1.0.1
```

Topics with content are rendered as sections. A topic named `default` is rendered without a topic heading; other topics are rendered as headings.

#### Archiving

The archive tool requires the configuration because it uses the configured formatter to determine the version and phase from the generated filename.

Archive hierarchy is optional. Configure a comma-separated sequence of
version components in the root configuration:

```xml
<config version="1">
    <archive hierarchy="phase,major,patch,minor"
             append-numeric-version-directory="false"/>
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

The hierarchy accepts these values:

| Value | Directory component |
| --- | --- |
| `phase` | The release phase, such as `release` or `beta` |
| `major` | The major version number |
| `minor` | The minor version number |
| `patch` | The patch version number |
| `numeric-version` | The full numeric version, such as `1.2.3` |

Values may be used in any order. Repeated values are allowed. By default, the
archiver appends the full numeric version as a final directory after the
configured hierarchy (and uses it as the directory when the hierarchy is
empty), preserving the existing behavior. Set
`append-numeric-version-directory="false"` to disable that extra directory.
Use `"true"` to enable it explicitly. When disabled, use `numeric-version` in
the hierarchy if you still want a full-version directory.

Usage:

```bash
./ChangelogTool --archive <config> --numeric-version=major.minor.patch [--phase=name]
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

## Local workflow

```bash
CONFIG=changelog_config.xml

# 1. Add one or more files to changelogs/patches/

# 2. Cumulate and remove processed patch files
./ChangelogTool --cumulate "$CONFIG"

# 3. Render and publish the Markdown changelog
./ChangelogTool --markdown "$CONFIG" --numeric-version=1.0.1

# 4. Move XML and Markdown into the archive
./ChangelogTool --archive "$CONFIG" --numeric-version=1.0.1
```

## Building

Build all modules and native tools with:

```bash
mvn clean package
```

The native executable is produced under
`changelog-tool/changelog-tool-core/target`.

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
5. Determines the release version.
6. Generates and renders the changelog.
7. Archives the generated changelog.
8. Commits the release changes and creates a `releases/<version>` tag.
9. Publishes a GitHub release using `changelogs/CHANGELOG.md` as its body.

The configuration path must point to the repository configuration file:

```text
changelog_config.xml
```

The release workflow invokes `ChangelogTool` with `--cumulate`, `--markdown`,
and `--archive`.

## Development notes

- Keep project-specific changelog behavior in `config.v1.xsd`-validated configuration.
- Treat `changelogs/cumulated` as a working directory and `changelogs/archive` as the historical output.
- Patch files are intentionally short-lived in the current cumulation workflow because successful processing deletes them.
