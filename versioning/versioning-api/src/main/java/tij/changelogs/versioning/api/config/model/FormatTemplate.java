package tij.changelogs.versioning.api.config.model;

import org.w3c.dom.Element;
import org.w3c.dom.Node;
import tij.changelogs.versioning.api.config.model.format.ConditionalFormatPart;
import tij.changelogs.versioning.api.config.model.format.IFormatPart;
import tij.changelogs.versioning.api.config.model.format.OptionalFormatPart;
import tij.changelogs.versioning.api.config.model.format.TextFormatPart;
import tij.changelogs.versioning.api.config.model.format.VariableFormatPart;
import tij.changelogs.versioning.api.model.VersionState;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public final class FormatTemplate {
    private final List<IFormatPart> parts;

    private FormatTemplate(List<IFormatPart> parts) {
        this.parts = List.copyOf(parts);
    }

    public static FormatTemplate literal(String value) {
        return parse(value);
    }

    public static FormatTemplate fromXml(Element format) {
        Element first = firstElement(format);
        if (first == null) {
            return parse(format.getTextContent());
        }
        List<IFormatPart> parts = new ArrayList<>();
        for (Node node = format.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node.getNodeType() != Node.ELEMENT_NODE) continue;
            Element element = (Element) node;
            switch (element.getTagName()) {
                case "text" -> parts.addAll(parse(element.getTextContent()).parts);
                case "if", "else-if" -> parts.add(new ConditionalFormatPart(
                        variable(element.getAttribute("test")), childTemplate(element), null));
                case "else" -> {
                    if (parts.isEmpty() || !(parts.getLast() instanceof ConditionalFormatPart conditional)) {
                        throw new IllegalArgumentException("else must follow if in a format");
                    }
                    conditional.falseTemplate = childTemplate(element);
                }
                default -> throw new IllegalArgumentException("Unknown format element: " + element.getTagName());
            }
        }
        return new FormatTemplate(parts);
    }

    public static FormatTemplate parse(String value) {
        List<IFormatPart> parts = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            if (value.startsWith("{#", i) || value.startsWith("{!#", i)) {
                int offset = value.startsWith("{!#", i) ? 3 : 2;
                int end = value.indexOf('}', i + offset);
                if (end < 0) {
                    throw new IllegalArgumentException("Unclosed variable in format: " + value);
                }
                appendText(parts, text);
                parts.add(new VariableFormatPart(value.substring(i + offset, end)));
                i = end;
            } else if (current == '[') {
                int end = value.indexOf(']', i + 1);
                if (end < 0) {
                    throw new IllegalArgumentException("Unclosed capture group in format: " + value);
                }
                appendText(parts, text);
                String group = value.substring(i + 1, end);
                String primary = null;
                for (String token : variables(group)) {
                    if (token.startsWith("!")) {
                        if (primary != null) {
                            throw new IllegalArgumentException("Capture group has multiple primary variables: " + group);
                        }
                        primary = token.substring(1);
                    }
                }
                if (primary == null) {
                    throw new IllegalArgumentException("Capture group needs a primary variable: " + group);
                }
                parts.add(new OptionalFormatPart(parse(group).parts, primary));
                i = end;
            } else if (current == '\\' && i + 1 < value.length()
                    && (value.charAt(i + 1) == '[' || value.charAt(i + 1) == ']')) {
                text.append(value.charAt(++i));
            } else {
                text.append(current);
            }
        }
        appendText(parts, text);
        return new FormatTemplate(parts);
    }

    public String render(VersionState state) {
        Function<String, String> values = name -> switch (name) {
            case "name" -> state.phase().name();
            case "id" -> state.phase().id();
            case "numeric-version" -> state.numericVersion();
            case "snapshot" -> state.snapshot() ? "SNAPSHOT" : null;
            default -> null;
        };
        return render(values);
    }

    public String render(Function<String, String> values) {
        StringBuilder result = new StringBuilder();
        for (IFormatPart part : parts) {
            part.render(result, values);
        }
        return result.toString();
    }

    private static List<String> variables(String value) {
        List<String> result = new ArrayList<>();
        for (int start = 0; start < value.length(); start++) {
            if (value.charAt(start) != '{'
                    || start + 2 >= value.length()
                    || (value.charAt(start + 1) != '#' && !value.startsWith("!#", start + 1))) {
                continue;
            }
            int end = value.indexOf('}', start);
            if (end < 0) {
                throw new IllegalArgumentException("Unclosed variable in format: " + value);
            }
            boolean primary = value.charAt(start + 1) == '!';
            result.add((primary ? "!" : "") + value.substring(start + (primary ? 3 : 2), end));
            start = end;
        }
        return result;
    }

    private static String variable(String expression) {
        String value = expression.trim();
        if (value.startsWith("{#") && value.endsWith("}")) {
            return value.substring(2, value.length() - 1);
        }
        throw new IllegalArgumentException("Condition must contain one variable: " + expression);
    }

    private static FormatTemplate childTemplate(Element parent) {
        Element text = firstElement(parent);
        if (text == null || !"text".equals(text.getTagName())) {
            throw new IllegalArgumentException(parent.getTagName() + " requires a text child");
        }
        return parse(text.getTextContent());
    }

    private static Element firstElement(Element parent) {
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node.getNodeType() == Node.ELEMENT_NODE) return (Element) node;
        }
        return null;
    }

    private static void appendText(List<IFormatPart> parts, StringBuilder text) {
        if (!text.isEmpty()) {
            parts.add(new TextFormatPart(text.toString()));
            text.setLength(0);
        }
    }
}
