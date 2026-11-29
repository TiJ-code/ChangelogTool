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

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpressionException;
import javax.xml.xpath.XPathFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;

public final class VersioningService implements VersioningOperations {
    private final Path projectDirectory;
    private final VersioningConfig config;

    public VersioningService(Path projectDirectory, VersioningConfig config) {
        this.projectDirectory = projectDirectory;
        this.config = config;
    }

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

    public void write(VersionState state) throws IOException, VersioningException {
        boolean updated = false;
        for (VersioningRule rule : config.rules()) {
            for (Path file : matchingFiles(rule)) {
                if (rule.useXPath()) {
                    updated |= writeVersionWithXPath(rule, file, state.value());
                } else {
                    String contents = Files.readString(file, StandardCharsets.UTF_8);
                    Matcher matcher = rule.versionRegex().matcher(contents);
                    if (!matcher.find() || matcher.groupCount() < 1) {
                        continue;
                    }
                    String value = Matcher.quoteReplacement(state.value());
                    String updatedContents = contents.substring(0, matcher.start(1)) + value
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

    public VersionState bump(String component) throws IOException, VersioningException {
        VersionState current = read();
        VersionState result = new VersionState(current.phase(), current.numeric().bump(component), true);
        write(result);
        return result;
    }

    public VersionState release() throws IOException, VersioningException {
        VersionState current = read();
        VersionState result = new VersionState(current.phase(), current.numeric(), false);
        write(result);
        return result;
    }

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
        String normalized = value.trim();
        boolean snapshot = normalized.endsWith("-SNAPSHOT");
        if (snapshot) {
            normalized = normalized.substring(0, normalized.length() - "-SNAPSHOT".length());
        }
        String[] parts = normalized.split("\\.");
        if (parts.length != 3) {
            throw new VersioningException("Version must have major.minor.patch: " + value);
        }
        try {
            NumericVersion numeric = new NumericVersion(
                    Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
            for (PhaseModel phase : config.phases().values()) {
                VersionState candidate = new VersionState(phase, numeric, snapshot);
                if (FormatRenderer.render(candidate, "file").equals(value.trim())) {
                    return candidate;
                }
            }
            return new VersionState(config.getInitialPhase(), numeric, snapshot);
        } catch (IllegalArgumentException e) {
            throw new VersioningException("Invalid numeric version: " + value);
        }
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

    private String readVersionWithXPath(VersioningRule rule, Path source) throws IOException, VersioningException {
        String contents = Files.readString(source, StandardCharsets.UTF_8);

        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(false);

            Document document = factory
                    .newDocumentBuilder()
                    .parse(new InputSource(new StringReader(contents)));

            XPath xpath = XPathFactory
                    .newInstance()
                    .newXPath();

            return xpath.evaluate(rule.xPath(), document, XPathConstants.STRING).toString();
        } catch (ParserConfigurationException | SAXException | XPathExpressionException ex) {
            throw new VersioningException(
                    "XPath '" + rule.xPath() + "' did not match " + source
            );
        }
    }

    private boolean writeVersionWithXPath(VersioningRule rule, Path source, String value)
                throws IOException, VersioningException {
            String contents = Files.readString(source, StandardCharsets.UTF_8);

            try {
                DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
                factory.setNamespaceAware(false);
                Document document = factory.newDocumentBuilder()
                        .parse(new InputSource(new StringReader(contents)));
                XPath xpath = XPathFactory.newInstance().newXPath();
                Node node = (Node) xpath.evaluate(rule.xPath(), document, XPathConstants.NODE);
                if (node == null) {
                    return false;
                }
                node.setTextContent(value);

                Transformer transformer = TransformerFactory.newInstance().newTransformer();
                transformer.setOutputProperty(OutputKeys.INDENT, "yes");
                transformer.transform(new DOMSource(document), new StreamResult(source.toFile()));
                return true;
            } catch (ParserConfigurationException | SAXException | XPathExpressionException | TransformerException ex) {
                throw new VersioningException(
                        "XPath '" + rule.xPath() + "' could not update " + source
                );
            }
    }

    private String relative(Path path) {
        return projectDirectory.relativize(path).toString().replace(path.getFileSystem().getSeparator(), "/");
    }
}
