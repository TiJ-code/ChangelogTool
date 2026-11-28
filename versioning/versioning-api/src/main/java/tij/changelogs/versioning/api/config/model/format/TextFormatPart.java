package tij.changelogs.versioning.api.config.model.format;

import java.util.function.Function;

public record TextFormatPart(
        String value
) implements IFormatPart {
    @Override
    public void render(StringBuilder result, Function<String, String> values) {
        result.append(value);
    }
}
