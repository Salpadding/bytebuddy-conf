package org.example.bytebuddy.conf;

import lombok.SneakyThrows;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.instrument.Instrumentation;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.jar.JarFile;
import java.util.stream.Collectors;

import static org.example.bytebuddy.conf.AgentLogger.log;
import static org.example.bytebuddy.conf.Constants.*;

/**
 * Bootstrap loader for the Java agent.
 * Handles configuration loading, classpath setup, and agent initialization.
 */
public class PremainLoader {

    private static Configuration configuration;
    private static ClassLoader agentClassLoader;

    private PremainLoader() {
        // Utility class
    }

    static List<JarSearch.JarFile> getExternalJarFiles() {
        return Arrays.asList(
            new JarSearch.JarFile(null, "org.yaml", "snakeyaml",
                Arrays.asList("2.0", "2.1", "2.2", "2.3"), new ArrayList<>()),
            new JarSearch.JarFile(null, "net.bytebuddy", "byte-buddy-agent",
                Arrays.asList("1.14.10", "1.14.12"), new ArrayList<>()),
            new JarSearch.JarFile(null, "net.bytebuddy", "byte-buddy",
                Arrays.asList("1.14.10", "1.14.12"), new ArrayList<>())
        );
    }

    public static List<String> readLines(InputStream in) {
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        return reader.lines().collect(Collectors.toList());
    }

    @SneakyThrows
    public static void premain(String agentArgs, Instrumentation inst) {
        System.out.println("PremainLoader.premain classloader = " + PremainLoader.class.getClassLoader());
        final String agentMain = DEFAULT_PREMAIN_CLASS;

        URL configUrl = resolveConfigUrl();
        if (configUrl == null) {
            log(PremainLoader.class, "configuration not found");
            return;
        }

        // parse directives from yaml
        PremainLoaderConf conf = new PremainLoaderConf();
        conf.parseDirectives(configUrl);
        List<String> classpathUrls = conf.getClasspathUrls();
        List<String> bootClasspathUrls = conf.getBootClasspathUrls();
        if (!conf.getJarSearchDirs().isEmpty()) {
            JarSearch.setSearchDirs(conf.getJarSearchDirs());
        }
        List<JarSearch.JarFile> externalJarFiles = getExternalJarFiles();
        JarSearch.searchDependencies(externalJarFiles);

        // add snakeyaml to url class loader
        addMatchedJarsToClasspath(externalJarFiles.get(0), classpathUrls);

        try (URLClassLoader urlClassLoader = createClassLoader(classpathUrls, PremainLoader.class.getClassLoader())) {
            loadConfiguration(urlClassLoader, configUrl, inst, agentMain);
        }

        appendBootClasspathDirectives(bootClasspathUrls, inst);
        appendByteBuddyJars(externalJarFiles, inst);
        addAgentClasspathEntries(classpathUrls);

        log(PremainLoader.class, "create agent class loader with urls: " + String.join(":", classpathUrls));
        agentClassLoader = createClassLoader(classpathUrls, PremainLoader.class.getClassLoader());

        invokeAgentPremain(configuration.getPremainClass(), agentArgs, inst);
    }

    @SneakyThrows
    private static URL resolveConfigUrl() {
        String agentConfig = System.getProperty(PROP_CONFIG);

        URL configUrl = ClassLoader.getSystemClassLoader()
            .getResource(PROP_CONFIG.replace('.', '/') + ".yaml");

        if (configUrl != null) {
            log(PremainLoader.class, "agent config found in classpath: " + configUrl);
        }

        if (agentConfig != null && !agentConfig.isBlank() && Files.exists(Paths.get(agentConfig))) {
            configUrl = Paths.get(agentConfig).toUri().toURL();
        }

        return configUrl;
    }

    private static void appendBootClasspathDirectives(List<String> bootClasspathUrls, Instrumentation inst) {
        for (String jar : bootClasspathUrls) {
            appendJarPath(jar, inst);
        }
    }

    private static void addMatchedJarsToClasspath(JarSearch.JarFile jarFile, List<String> classpathUrls) {
        for (java.nio.file.Path matched : jarFile.getMatched()) {
            classpathUrls.add(matched.toString());
        }
    }

    @SneakyThrows
    private static void loadConfiguration(URLClassLoader urlClassLoader, URL configUrl,
                                          Instrumentation inst, final String defaultPremainClass) {
        Class<?> yamlClass = urlClassLoader.loadClass("org.yaml.snakeyaml.Yaml");
        ClassLoader backup = Thread.currentThread().getContextClassLoader();
        Thread.currentThread().setContextClassLoader(urlClassLoader);

        try {
            Object yaml = yamlClass.getConstructor().newInstance();

            try (InputStream in = configUrl.openStream()) {
                String content = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                configuration = (Configuration) yaml.getClass()
                    .getDeclaredMethod("loadAs", String.class, Class.class)
                    .invoke(yaml, content, Configuration.class);

                appendBootstrapClassLoader(configuration.getBootClasspath(), inst);

                if (configuration.getPremainClass() == null) {
                    configuration.setPremainClass(defaultPremainClass);
                }
            }
        } finally {
            Thread.currentThread().setContextClassLoader(backup);
        }
    }

    private static void appendByteBuddyJars(List<JarSearch.JarFile> externalJarFiles, Instrumentation inst) {
        for (JarSearch.JarFile jarFile : externalJarFiles.subList(1, 3)) {
            for (java.nio.file.Path matched : jarFile.getMatched()) {
                appendJarPath(matched.toString(), inst);
            }
        }
    }

    private static void addAgentClasspathEntries(List<String> classpathUrls) {
        if (configuration.getAgentClasspath() == null) {
            return;
        }
        for (String cp : configuration.getAgentClasspath()) {
            log(PremainLoader.class, "appending classpath entry: " + cp);
            classpathUrls.add(cp);
        }
    }

    @SneakyThrows
    private static void invokeAgentPremain(String agentMain, String agentArgs, Instrumentation inst) {
        Class<?> agentMainClass = agentClassLoader.loadClass(agentMain);
        agentMainClass.getDeclaredMethod("premain", String.class, Instrumentation.class)
            .invoke(null, agentArgs, inst);
    }

    @SneakyThrows
    public static void appendBootstrapClassLoader(List<JarSearch.JarFile> jarFiles, Instrumentation inst) {
        if (jarFiles == null || jarFiles.isEmpty()) {
            return;
        }

        List<JarSearch.JarFile> jars = jarFiles.stream()
            .filter(Objects::nonNull)
            .toList();

        if (jars.isEmpty()) {
            return;
        }

        List<JarSearch.JarFile> toSearch = jars.stream()
            .filter(PremainLoader::needsSearch)
            .peek(jar -> {
                if (jar.getMatched() == null) {
                    jar.setMatched(new ArrayList<>());
                }
            })
            .toList();

        if (!toSearch.isEmpty()) {
            JarSearch.searchDependencies(toSearch);
        }

        jars.forEach(jar -> appendJarFile(jar, inst));
    }

    private static boolean needsSearch(JarSearch.JarFile jar) {
        return jar.getPath() == null
            && jar.getGroup() != null
            && jar.getArtifact() != null
            && jar.getVersions() != null
            && !jar.getVersions().isEmpty();
    }

    public static void appendBootstrapClassLoader(JarSearch.JarFile[] jars, Instrumentation inst) {
        if (jars == null) {
            return;
        }
        appendBootstrapClassLoader(Arrays.asList(jars), inst);
    }

    @SneakyThrows
    private static void appendJarFile(JarSearch.JarFile jar, Instrumentation inst) {
        if (jar == null) {
            return;
        }
        if (jar.getPath() != null) {
            appendJarPath(jar.getPath().toString(), inst);
        }
    }

    @SneakyThrows
    private static void appendJarPath(String jar, Instrumentation inst) {
        if (jar == null || !jar.endsWith(".jar")) {
            return;
        }
        log(PremainLoader.class, "appending boot classpath entry: " + jar);
        inst.appendToBootstrapClassLoaderSearch(new JarFile(jar.trim()));
    }

    public static URL toURL(String path) {
        if (path == null || path.isBlank()) {
            return null;
        }
        try {
            return new File(path).toURI().toURL();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static URLClassLoader createClassLoader(List<String> classpathUrls, ClassLoader parent) {
        List<URL> urls = classpathUrls.stream()
            .map(PremainLoader::toURL)
            .filter(Objects::nonNull)
            .toList();

        return new URLClassLoader(urls.toArray(new URL[0]), parent);
    }

    public static Configuration getConfiguration() {
        return configuration;
    }

    public static ClassLoader getAgentClassLoader() {
        return agentClassLoader;
    }
}
