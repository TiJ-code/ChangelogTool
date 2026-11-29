package tij.changelogs.config;

import tij.changelogs.config.model.ArchiveConfig;
import tij.changelogs.config.model.ComponentConfig;
import tij.changelogs.config.model.TopicConfig;
import java.util.List;
import java.util.Map;

public record Config(
        Map<String, String> categories,
        Map<String, ComponentConfig> components,
        List<TopicConfig> topics,
        List<String> breakingLevels,
        ArchiveConfig archiveConfig
) {
    public Config(
            Map<String, String> categories,
            Map<String, ComponentConfig> components,
            List<TopicConfig> topics,
            List<String> breakingLevels
    ) {
        this(categories, components, topics, breakingLevels, ArchiveConfig.DEFAULT);
    }
}
