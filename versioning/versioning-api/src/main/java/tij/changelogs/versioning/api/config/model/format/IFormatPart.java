package tij.changelogs.versioning.api.config.model.format;

import java.util.function.Function;

public interface IFormatPart {
    void render(StringBuilder result, Function<String, String> values);
}
