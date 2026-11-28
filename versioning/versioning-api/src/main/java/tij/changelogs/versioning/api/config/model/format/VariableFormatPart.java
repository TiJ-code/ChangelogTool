package tij.changelogs.versioning.api.config.model.format;

import java.util.function.Function;

public record VariableFormatPart(
        String name
) implements IFormatPart {
    @Override
    public void render(StringBuilder result, Function<String, String> values) {
        String value = values.apply(name);
        if (value != null) {
            result.append(value);
        }
    }
}
