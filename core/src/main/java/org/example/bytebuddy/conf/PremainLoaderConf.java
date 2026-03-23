package org.example.bytebuddy.conf;

import lombok.Data;
import lombok.SneakyThrows;

import java.io.File;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

import static org.example.bytebuddy.conf.AgentLogger.log;
import static org.example.bytebuddy.conf.Constants.*;

@Data
public class PremainLoaderConf {
    private List<String> classpathUrls = new ArrayList<>();
    private List<String> bootClasspathUrls = new ArrayList<>();
    private List<String> jarSearchDirs = new ArrayList<>();

    // #!cp+=a.jar:b.jar -> ["a.jar", "b.jar"]
    private static void addEntries(String line, String directive, List<String> target, String label) {
        String value = line.substring(directive.length()).trim();
        for (String entry : value.split(File.pathSeparator)) {
            if (!entry.isBlank()) {
                log(PremainLoaderConf.class, "appending " + label + " entry: " + entry.trim());
                target.add(entry.trim());
            }
        }
    }

    @SneakyThrows
    public void parseDirectives(URL configUrl) {
        for (String line : PremainLoader.readLines(configUrl.openStream())) {
            if (line.startsWith(CLASSPATH_DIRECTIVE)) {
                addEntries(line, CLASSPATH_DIRECTIVE, this.classpathUrls, "classpath");
                continue;
            }
            if (line.startsWith(BOOTCLASSPATH_DIRECTIVE)) {
                addEntries(line, BOOTCLASSPATH_DIRECTIVE, this.bootClasspathUrls, "boot classpath");
                continue;
            }
            if (line.startsWith(JAR_SEARCH_DIRS_DIRECTIVE)) {
                addEntries(line, JAR_SEARCH_DIRS_DIRECTIVE, this.jarSearchDirs, "jar-search-dirs");
            }
        }
    }
}
