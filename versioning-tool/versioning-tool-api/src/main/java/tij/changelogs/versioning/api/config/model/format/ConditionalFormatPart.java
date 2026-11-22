package tij.changelogs.versioning.api.config.model.format;

import tij.changelogs.versioning.api.config.model.FormatTemplate;

import java.util.function.Function;

public final class ConditionalFormatPart implements IFormatPart {
    public final String test;
    public final FormatTemplate trueTemplate;
    public FormatTemplate falseTemplate;

    public ConditionalFormatPart(String test, FormatTemplate trueTemplate, FormatTemplate falseTemplate) {
        this.test = test;
        this.trueTemplate = trueTemplate;
        this.falseTemplate = falseTemplate;
    }


    @Override
    public void render(StringBuilder result, Function<String, String> values) {
        FormatTemplate selected = values.apply(test) != null
                ? trueTemplate
                : falseTemplate;
        result.append(selected.render(values));
    }
}
