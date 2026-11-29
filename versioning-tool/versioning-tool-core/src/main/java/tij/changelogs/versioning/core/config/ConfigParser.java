package tij.changelogs.versioning.core.config;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;
import tij.changelogs.versioning.api.config.ConfigConstants;
import tij.changelogs.versioning.api.config.model.FormatTemplate;
import tij.changelogs.versioning.api.config.model.PhaseModel;
import tij.changelogs.versioning.api.config.model.VersioningConfig;
import tij.changelogs.versioning.api.config.model.VersioningRule;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.validation.SchemaFactory;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Parser for the versioning_config.xml file.
 * Converts XML configuration into a strongly-typed VersioningConfig object.
 */
public class ConfigParser {

    private static final String SCHEMA_LOCATION = "/config.xsd";

    /**
     * Parses the versioning configuration from an input stream.
     *
     * @param configStream the input stream containing the XML configuration
     * @return the parsed VersioningConfig object
     * @throws ConfigParseException if parsing fails
     */
    public VersioningConfig parse(InputStream configStream) throws ConfigParseException {
        try {
            Document document = loadAndValidateXml(configStream);
            return parseDocument(document);
        } catch (ConfigParseException e) {
            throw e;
        } catch (Exception e) {
            throw new ConfigParseException("Failed to parse configuration: " + e.getMessage(), e);
        }
    }

    /**
     * Loads and validates the XML document against the schema.
     *
     * @param configStream the input stream containing the XML configuration
     * @return the parsed Document
     * @throws ParserConfigurationException if the XML parser cannot be configured
     * @throws IOException if an I/O error occurs
     * @throws SAXException if a SAX error occurs
     */
    private Document loadAndValidateXml(InputStream configStream)
            throws ParserConfigurationException, IOException, SAXException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setExpandEntityReferences(false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        factory.setNamespaceAware(true);
        SchemaFactory schemaFactory = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
        try (InputStream schemaStream = ConfigParser.class.getResourceAsStream(SCHEMA_LOCATION)) {
            if (schemaStream == null) {
                throw new IOException("Schema not found: " + SCHEMA_LOCATION);
            }
            factory.setSchema(schemaFactory.newSchema(new javax.xml.transform.stream.StreamSource(schemaStream)));
        }

        DocumentBuilder builder = factory.newDocumentBuilder();
        builder.setErrorHandler(new org.xml.sax.helpers.DefaultHandler());
        return builder.parse(configStream);
    }

    /**
     * Parses the document and extracts the configuration.
     *
     * @param document the DOM document
     * @return the parsed VersioningConfig object
     * @throws ConfigParseException if parsing fails
     */
    private VersioningConfig parseDocument(Document document) throws ConfigParseException {
        Element rootElement = document.getDocumentElement();

        if (!"config".equals(rootElement.getNodeName())) {
            throw new ConfigParseException("Root element must be 'config'");
        }

        String version = rootElement.getAttribute("version");
        if (version.isEmpty()) {
            throw new ConfigParseException("config element must have a 'version' attribute");
        }

        int versionNumber = parseVersion(version);
        if (versionNumber != ConfigConstants.CURRENT_SUPPORTED_VERSION) {
            throw new ConfigParseException(
                    "Unsupported config version: " + versionNumber
                            + ". Expected: " + ConfigConstants.CURRENT_SUPPORTED_VERSION
            );
        }

        Element phasesElement = getRequiredChild(rootElement, "phases");
        String initialId = phasesElement.getAttribute("initialId");
        if (initialId.isEmpty()) {
            throw new ConfigParseException("phases element must have an 'initialId' attribute");
        }

        Map<String, PhaseModel> phases = parsePhasesElement(phasesElement);

        if (!phases.containsKey(initialId)) {
            throw new ConfigParseException("Initial phase '" + initialId + "' not found");
        }
        for (PhaseModel phase : phases.values()) {
            if (phase.nextPhaseId() != null && !phases.containsKey(phase.nextPhaseId())) {
                throw new ConfigParseException("Next phase '" + phase.nextPhaseId()
                        + "' referenced by '" + phase.id() + "' was not found");
            }
        }

        return new VersioningConfig(versionNumber, initialId, phases, parseRules(rootElement));
    }

    private List<VersioningRule> parseRules(Element root) throws ConfigParseException {
        Element versioning = getDirectChild(root, "rules");
        if (versioning == null) {
            versioning = getDirectChild(root, "versioning");
        }
        if (versioning == null) {
            return List.of();
        }
        List<VersioningRule> rules = new ArrayList<>();
        NodeList nodes = versioning.getElementsByTagName("rule");
        for (int i = 0; i < nodes.getLength(); i++) {
            Element rule = (Element) nodes.item(i);
            String name = requiredAttribute(rule, "name");
            Element filename = getRequiredChild(rule, "filename");
            Element version = getRequiredChild(rule, "version");
            String rootFile = rule.getAttribute("root").trim();
            if (rootFile.isEmpty()) {
                rootFile = filename.getAttribute("root").trim();
            }
            String filenameRegex = requiredAttribute(filename, "regex");

            String versionRegex = version.hasAttribute("regex")
                    ? version.getAttribute("regex")
                    : null;

            String xpath = version.hasAttribute("xpath")
                    ? version.getAttribute("xpath")
                    : null;

            boolean hasRegex = versionRegex != null && !versionRegex.isBlank();
            boolean hasXPath = xpath != null && !xpath.isBlank();
            if (hasRegex == hasXPath) {
                throw new ConfigParseException(
                        "Version rule '" + name
                                + "' must define exactly one of 'regex' or 'xpath'");
            }

            String xpathPrefix = version.hasAttribute("xpath.prefix")
                    ? version.getAttribute("xpath.prefix")
                    : null;

            String xpathUri = version.hasAttribute("xpath.uri")
                    ? version.getAttribute("xpath.uri")
                    : null;

            try {
                rules.add(new VersioningRule(
                        name,
                        filenameRegex,
                        versionRegex,
                        xpath,
                        xpathPrefix,
                        xpathUri,
                        rootFile.isEmpty() ? null : rootFile
                ));
            } catch (RuntimeException e) {
                throw new ConfigParseException("Invalid regular expression in rule '" + name + "'", e);
            }
        }
        return List.copyOf(rules);
    }

    private String requiredAttribute(Element element, String name) throws ConfigParseException {
        String value = element.getAttribute(name).trim();
        if (value.isEmpty()) {
            throw new ConfigParseException(element.getTagName() + " requires a '" + name + "' attribute");
        }
        return value;
    }

    /**
     * Parses the phases element and extracts all phase models.
     *
     * @param phasesElement the phases DOM element
     * @return a map of phase id to PhaseModel
     * @throws ConfigParseException if parsing fails
     */
    private Map<String, PhaseModel> parsePhasesElement(Element phasesElement) throws ConfigParseException {
        Map<String, PhaseModel> phases = new LinkedHashMap<>();
        NodeList phaseNodes = phasesElement.getElementsByTagName("phase");

        if (phaseNodes.getLength() == 0) {
            throw new ConfigParseException("At least one 'phase' element is required");
        }

        for (int i = 0; i < phaseNodes.getLength(); i++) {
            Element phaseElement = (Element) phaseNodes.item(i);
            PhaseModel phase = parsePhaseElement(phaseElement);
            if (phases.containsKey(phase.id())) {
                throw new ConfigParseException("Duplicate phase id: " + phase.id());
            }
            phases.put(phase.id(), phase);
        }

        return phases;
    }

    /**
     * Parses a single phase element.
     *
     * @param phaseElement the phase DOM element
     * @return the parsed PhaseModel
     * @throws ConfigParseException if parsing fails
     */
    private PhaseModel parsePhaseElement(Element phaseElement) throws ConfigParseException {
        String id = phaseElement.getAttribute("id");
        if (id.isEmpty()) {
            throw new ConfigParseException("phase element must have an 'id' attribute");
        }

        String name = getRequiredChildText(phaseElement, "name");

        String nextPhaseId = parseNextElement(phaseElement);

        String displayFormat = null;
        String fileFormat = null;
        FormatTemplate displayTemplate = null;
        FormatTemplate fileTemplate = null;

        Element formatsElement = getRequiredChild(phaseElement, "formats");
        NodeList formatNodes = formatsElement.getElementsByTagName("format");

        if (formatNodes.getLength() == 0) {
            throw new ConfigParseException("At least one 'format' element is required in phase '" + id + "'");
        }

        for (int i = 0; i < formatNodes.getLength(); i++) {
            Element formatElement = (Element) formatNodes.item(i);
            String formatType = formatElement.getAttribute("type");
            String formatValue = formatElement.getTextContent().trim();

            if (formatValue.isEmpty() && formatElement.getElementsByTagName("*").getLength() == 0) {
                throw new ConfigParseException("format element in phase '" + id + "' cannot be empty");
            }

            switch (formatType) {
                case ConfigConstants.FORMAT_TYPE__DISPLAY:
                    if (displayFormat != null) {
                        throw new ConfigParseException("Duplicate 'display' format in phase '" + id + "'");
                    }
                    displayFormat = formatValue;
                    displayTemplate = parseFormatTemplate(formatElement, id);
                    break;
                case ConfigConstants.FORMAT_TYPE__FILE:
                    if (fileFormat != null) {
                        throw new ConfigParseException("Duplicate 'file' format in phase '" + id + "'");
                    }
                    fileFormat = formatValue;
                    fileTemplate = parseFormatTemplate(formatElement, id);
                    break;
                default:
                    throw new ConfigParseException(
                            "Unknown format type '" + formatType + "' in phase '" + id
                                    + "'. Must be 'display' or 'file'"
                    );
            }
        }

        if (displayFormat == null) {
            throw new ConfigParseException("Missing required 'display' format in phase '" + id + "'");
        }
        if (fileFormat == null) {
            throw new ConfigParseException("Missing required 'file' format in phase '" + id + "'");
        }

        return new PhaseModel(id, name, nextPhaseId, displayFormat, fileFormat,
                displayTemplate, fileTemplate);
    }

    private FormatTemplate parseFormatTemplate(
            Element formatElement, String phaseId) throws ConfigParseException {
        try {
            return FormatTemplate.fromXml(formatElement);
        } catch (IllegalArgumentException e) {
            throw new ConfigParseException("Invalid format in phase '" + phaseId + "': " + e.getMessage(), e);
        }
    }

    /**
     * Parses the next element to extract the next phase id (if any).
     *
     * @param phaseElement the phase DOM element
     * @return the next phase id, or null if not specified
     * @throws ConfigParseException if parsing fails
     */
    private String parseNextElement(Element phaseElement) throws ConfigParseException {
        Element nextElement = getOptionalChild(phaseElement, "next");
        if (nextElement == null) {
            return null;
        }

        String nextPhaseId = nextElement.getAttribute("id");
        if (!nextPhaseId.isEmpty()) {
            return nextPhaseId;
        }

        NodeList childNodes = nextElement.getChildNodes();
        for (int i = 0; i < childNodes.getLength(); i++) {
            Node node = childNodes.item(i);
            if (node.getNodeType() == Node.ELEMENT_NODE) {
                return null; // Future: could contain nested structure
            }
        }

        return null;
    }

    /**
     * Gets a required child element by tag name.
     *
     * @param parent the parent element
     * @param tagName the child element tag name
     * @return the child element
     * @throws ConfigParseException if the element is not found
     */
    private Element getRequiredChild(Element parent, String tagName) throws ConfigParseException {
        Element child = getOptionalChild(parent, tagName);
        if (child == null) {
            throw new ConfigParseException(
                    "Required element '" + tagName + "' not found in '" + parent.getTagName() + "'"
            );
        }
        return child;
    }

    /**
     * Gets an optional child element by tag name.
     *
     * @param parent the parent element
     * @param tagName the child element tag name
     * @return the child element, or null if not found
     */
    private Element getOptionalChild(Element parent, String tagName) {
        return getDirectChild(parent, tagName);
    }

    private Element getDirectChild(Element parent, String tagName) {
        NodeList nodes = parent.getChildNodes();
        for (int i = 0; i < nodes.getLength(); i++) {
            Node node = nodes.item(i);
            if (node.getNodeType() == Node.ELEMENT_NODE && tagName.equals(node.getNodeName())) {
                return (Element) node;
            }
        }
        return null;
    }

    /**
     * Gets the text content of a required child element.
     *
     * @param parent the parent element
     * @param tagName the child element tag name
     * @return the text content
     * @throws ConfigParseException if the element is not found or is empty
     */
    private String getRequiredChildText(Element parent, String tagName) throws ConfigParseException {
        Element child = getRequiredChild(parent, tagName);
        String text = child.getTextContent();
        if (text.isEmpty()) {
            throw new ConfigParseException("Element '" + tagName + "' cannot be empty");
        }
        return text;
    }

    /**
     * Parses a version string to an integer.
     *
     * @param version the version string
     * @return the version number
     * @throws ConfigParseException if the version is invalid
     */
    private int parseVersion(String version) throws ConfigParseException {
        try {
            return Integer.parseInt(version);
        } catch (NumberFormatException e) {
            throw new ConfigParseException("Invalid version number: " + version, e);
        }
    }
}
