package tij.changelogs.versioning.core;

import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import tij.changelogs.versioning.api.VersioningException;
import tij.changelogs.versioning.api.VersioningOperations;
import tij.changelogs.versioning.api.FormatRenderer;
import tij.changelogs.versioning.api.config.model.PhaseModel;
import tij.changelogs.versioning.api.config.model.VersioningConfig;
import tij.changelogs.versioning.api.config.model.VersioningRule;
import tij.changelogs.versioning.api.model.NumericVersion;
import tij.changelogs.versioning.api.model.VersionState;

import javax.xml.XMLConstants;
import javax.xml.namespace.NamespaceContext;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpressionException;
import javax.xml.xpath.XPathFactory;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class VersioningService implements VersioningOperations {
    private static final Pattern NUMERIC_VERSION = Pattern.compile("(\\d+)\\.(\\d+)\\.(\\d+)");

    private final Path projectDirectory;
    private final VersioningConfig config;

    public VersioningService(Path projectDirectory, VersioningConfig config) {
        this.projectDirectory = projectDirectory;
        this.config = config;
    }

    @Override
    public VersionState read() throws IOException, VersioningException {
        for (VersioningRule rule : config.rules()) {
            List<Path> files = matchingFiles(rule);
            if (files.isEmpty()) {
                continue;
            }
            Path source = sourceFile(rule, files);
            return parseState(readVersion(rule, source));
        }
        throw new VersioningException("No configured versioning rule matches a file in " + projectDirectory);
    }

    @Override
    public void write(VersionState state) throws IOException, VersioningException {
        String value = FormatRenderer.render(state, "file");
        boolean updated = false;
        for (VersioningRule rule : config.rules()) {
            for (Path file : matchingFiles(rule)) {
                if (rule.useXPath()) {
                    updated |= writeVersionWithXPath(rule, file, value);
                } else {
                    String contents = Files.readString(file, StandardCharsets.UTF_8);
                    Matcher matcher = rule.versionRegex().matcher(contents);
                    if (!matcher.find() || matcher.groupCount() < 1) {
                        continue;
                    }
                    String replacement = Matcher.quoteReplacement(value);
                    String updatedContents = contents.substring(0, matcher.start(1)) + replacement
                            + contents.substring(matcher.end(1));
                    Files.writeString(file, updatedContents, StandardCharsets.UTF_8);
                    updated = true;
                }
            }
        }
        if (!updated) {
            throw new VersioningException("No configured version value could be updated");
        }
    }

    @Override
    public VersionState bump(String component) throws IOException, VersioningException {
        VersionState current = read();
        VersionState result = new VersionState(current.phase(), current.numeric().bump(component), true);
        write(result);
        return result;
    }

    @Override
    public VersionState release() throws IOException, VersioningException {
        VersionState current = read();
        VersionState result = new VersionState(current.phase(), current.numeric(), false);
        write(result);
        return result;
    }

    @Override
    public VersionState set(String phaseId, NumericVersion version, boolean snapshot)
            throws IOException, VersioningException {
        PhaseModel phase = config.getPhase(phaseId);
        if (phase == null) {
            throw new VersioningException("Unknown phase: " + phaseId);
        }
        VersionState result = new VersionState(phase, version, snapshot);
        write(result);
        return result;
    }

    @Override
    public VersionState phase(String target, boolean force) throws IOException, VersioningException {
        VersionState current = read();
        String phaseId = "next".equals(target) ? current.phase().nextPhaseId() : target;
        if (phaseId == null || phaseId.isBlank()) {
            throw new VersioningException("Phase '" + current.phase().id() + "' has no next phase");
        }
        if (!force && !phaseId.equals(current.phase().nextPhaseId())) {
            throw new VersioningException("Phase '" + phaseId + "' is not the configured next phase; use --force");
        }
        return set(phaseId, new NumericVersion(1, 0, 0), true);
    }

    private VersionState parseState(String value) throws VersioningException {
        String trimmed = value.trim();
        Matcher matcher = NUMERIC_VERSION.matcher(trimmed);
        if (!matcher.find()) {
            throw new VersioningException("Version must contain major.minor.patch: " + value);
        }
        NumericVersion numeric;
        try {
            numeric = new NumericVersion(
                    Integer.parseInt(matcher.group(1)),
                    Integer.parseInt(matcher.group(2)),
                    Integer.parseInt(matcher.group(3)));
        } catch (IllegalArgumentException e) {
            throw new VersioningException("Invalid numeric version: " + value);
        }
        for (PhaseModel phase : config.phases().values()) {
            for (boolean snapshot : new boolean[] {true, false}) {
                VersionState candidate = new VersionState(phase, numeric, snapshot);
                if (FormatRenderer.render(candidate, "file").equals(trimmed)) {
                    return candidate;
                }
            }
        }
        return new VersionState(config.getInitialPhase(), numeric, trimmed.endsWith("-SNAPSHOT"));
    }

    private List<Path> matchingFiles(VersioningRule rule) throws IOException {
        try (var stream = Files.walk(projectDirectory)) {
            return stream.filter(Files::isRegularFile)
                    .filter(path -> rule.matches(relative(path)))
                    .sorted()
                    .toList();
        }
    }

    private Path sourceFile(VersioningRule rule, List<Path> files) throws VersioningException {
        if (files.size() == 1) {
            return files.getFirst();
        }
        if (rule.rootFile() == null) {
            throw new VersioningException("Rule '" + rule.name()
                    + "' matches multiple files; configure its root attribute");
        }
        return files.stream()
                .filter(path -> relative(path).equals(rule.rootFile())
                        || path.getFileName().toString().equals(rule.rootFile()))
                .findFirst()
                .orElseThrow(() -> new VersioningException("Root file '" + rule.rootFile()
                        + "' is not among files matched by rule '" + rule.name() + "'"));
    }

    private String readVersion(VersioningRule rule, Path source) throws IOException, VersioningException {
        String value;

        if (rule.useXPath()) {
            value = readVersionWithXPath(rule, source);
        } else {
            value = readVersionWithRegex(rule, source);
        }

        if (value == null || value.isBlank()) {
            throw new VersioningException(
                    "Versioning rule '" + rule.name() + "' did not produce a version for " + source
            );
        }

        return value;
    }

    private String readVersionWithRegex(VersioningRule rule, Path source) throws IOException, VersioningException {
        String contents = Files.readString(source, StandardCharsets.UTF_8);

        Matcher matcher = rule.versionRegex().matcher(contents);
        if (!matcher.find() || matcher.groupCount() < 1) {
            throw new VersioningException(
                    "Version regex '" + rule.name() + "' did not match " + source
            );
        }

        return matcher.group(1);
    }

    private String readVersionWithXPath(VersioningRule rule, Path source)
            throws IOException, VersioningException {

        String contents = Files.readString(source, StandardCharsets.UTF_8);

        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(rule.xPathPrefix() != null);

            Document document = factory
                    .newDocumentBuilder()
                    .parse(new InputSource(new StringReader(contents)));

            XPath xpath = createXPath(rule);

            Node node = (Node) xpath.evaluate(
                    rule.xPath(),
                    document,
                    XPathConstants.NODE
            );

            return node == null ? null : node.getTextContent();

        } catch (ParserConfigurationException | SAXException | XPathExpressionException ex) {
            throw new VersioningException(
                    "XPath '" + rule.xPath() + "' could not be evaluated for " + source
                            + ": " + ex.getMessage(),
                    ex
            );
        }
    }

    private boolean writeVersionWithXPath(
            VersioningRule rule,
            Path source,
            String value
    ) throws IOException, VersioningException {

        String contents = Files.readString(source, StandardCharsets.UTF_8);

        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(rule.xPathPrefix() != null);

            Document document = factory
                    .newDocumentBuilder()
                    .parse(new InputSource(new StringReader(contents)));

            XPath xpath = createXPath(rule);

            Node node = (Node) xpath.evaluate(
                    rule.xPath(),
                    document,
                    XPathConstants.NODE
            );

            if (node == null) {
                throw new VersioningException(
                        "XPath '" + rule.xPath() +
                                "' did not match a node in " + source
                );
            }

            String currentValue = node.getTextContent();

            if (currentValue == null || currentValue.isEmpty()) {
                throw new VersioningException(
                        "XPath '" + rule.xPath() +
                                "' selected an empty node in " + source
                );
            }

            int start = contents.indexOf(currentValue);

            if (start < 0) {
                throw new VersioningException(
                        "Could not locate selected node content in " + source
                );
            }

            String updatedContents =
                    contents.substring(0, start)
                            + value
                            + contents.substring(start + currentValue.length());

            Files.writeString(
                    source,
                    updatedContents,
                    StandardCharsets.UTF_8
            );

            return true;

        } catch (ParserConfigurationException | SAXException | XPathExpressionException ex) {
            throw new VersioningException(
                    "XPath '" + rule.xPath() +
                            "' could not select a node in " + source,
                    ex
            );
        }
    }

    private XPath createXPath(VersioningRule rule) throws VersioningException {
        XPath xpath = XPathFactory
                .newDefaultInstance()
                .newXPath();

        String prefix = rule.xPathPrefix();
        String uri = rule.xPathUri();

        if (prefix == null && uri == null) {
            return xpath;
        }

        if (prefix == null || uri == null) {
            throw new VersioningException(
                    "XPath namespace configuration for rule '" + rule.name()
                            + "' requires both xpath.prefix and xpath.uri"
            );
        }

        if (prefix.isBlank()) {
            throw new VersioningException(
                    "XPath namespace prefix for rule '" + rule.name() + "' must not be blank"
            );
        }

        if (uri.isBlank()) {
            throw new VersioningException(
                    "XPath namespace URI for rule '" + rule.name() + "' must not be blank"
            );
        }

        xpath.setNamespaceContext(new NamespaceContext() {
            @Override
            public String getNamespaceURI(String requestedPrefix) {
                if (requestedPrefix == null) {
                    return XMLConstants.NULL_NS_URI;
                }

                return prefix.equals(requestedPrefix)
                        ? uri
                        : XMLConstants.NULL_NS_URI;
            }

            @Override
            public String getPrefix(String namespaceURI) {
                return uri.equals(namespaceURI) ? prefix : null;
            }

            @Override
            public java.util.Iterator<String> getPrefixes(String namespaceURI) {
                return uri.equals(namespaceURI)
                        ? List.of(prefix).iterator()
                        : List.<String>of().iterator();
            }
        });

        return xpath;
    }

    private String relative(Path path) {
        return projectDirectory.relativize(path).toString().replace(path.getFileSystem().getSeparator(), "/");
    }
}
