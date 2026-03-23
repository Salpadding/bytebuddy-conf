package org.example.bytebuddy.conf;

/**
 * Constants used throughout the agent framework.
 */
public final class Constants {

    private Constants() {
        // Utility class
    }

    // System property keys
    public static final String PROP_CONFIG = "org.example.bytebuddy.conf.config";

    // Default values
    public static final String DEFAULT_PREMAIN_CLASS = "org.example.bytebuddy.conf.Premain";
    public static final String DELEGATE_CLASS_NAME = "org.example.bytebuddy.conf.Delegate";

    // ClassLoader types
    public static final String CLASSLOADER_SYSTEM = "system";
    public static final String CLASSLOADER_CONTEXT = "context";
    public static final String CLASSLOADER_AGENT = "agent";

    // Configuration file
    public static final String CONFIG_FILE_NAME = "agent.yaml";
    public static final String CLASSPATH_DIRECTIVE = "#!cp+=";
    public static final String BOOTCLASSPATH_DIRECTIVE = "#!bootcp+=";
    public static final String JAR_SEARCH_DIRS_DIRECTIVE = "#!jar-search-dirs=";
    public static final String INTERCEPT_SEPARATOR = "#";
}
