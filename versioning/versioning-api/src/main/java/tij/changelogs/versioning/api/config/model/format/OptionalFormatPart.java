package tij.changelogs.versioning.api.config.model.format;

import java.util.List;
import java.util.function.Function;

public record OptionalFormatPart(
        List<IFormatPart> parts,
        String primary
) implements IFormatPart {
    @Override
    public void render(StringBuilder result, Function<String, String> values) {
        if (values.apply(primary) == null) {
            return;
        }

        for (IFormatPart part : parts) {
            part.render(result, values);
        }
    }
}
