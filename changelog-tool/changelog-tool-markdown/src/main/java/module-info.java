module changelogs.markdown {
    exports tij.changelogs.markdown;

    requires changelogs.configParser;
    requires changelogs.xmlModel;
    requires changelogs.versioning.api;
    requires changelogs.versioning.core;
    requires java.xml;
    requires java.desktop;
}