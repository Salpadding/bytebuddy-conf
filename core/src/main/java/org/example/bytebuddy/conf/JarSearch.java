package org.example.bytebuddy.conf;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.RequiredArgsConstructor;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Utility for searching JAR files in Maven and Gradle local repositories.
 */
public class JarSearch {

    private static final String JAR_EXTENSION = ".jar";
    private static List<Path> searchDirs;

    private JarSearch() {
        // Utility class
    }

    public static void main(String[] args) {
        searchDependencies(PremainLoader.getExternalJarFiles());
    }

    /**
     * Searches for JAR files matching the given patterns in configured repositories.
     * For each pattern, resolves the expected Maven path ({@code {repo}/{group}/{artifact}/{version}/{artifact}-{version}.jar})
     * and adds matched JARs to the pattern's matched list.
     *
     * <p>Search directories are determined by the {@code org.example.bytebuddy.conf.jar-search-dirs}
     * system property (paths separated by {@link File#pathSeparator}), falling back to
     * {@code ~/.m2/repository} if not specified.
     *
     * @param jarFiles list of JAR patterns to search for; each pattern should have
     *                 group, artifact, and versions set; matched JARs are added to
     *                 each pattern's matched list
     */
    public static void searchDependencies(List<JarFile> jarFiles) {
        for (JarFile pattern : jarFiles) {
            pattern.search();
        }
    }

    private static Path resolveJarPath(Path repo, String group, String artifact, String version) {
        String groupPath = group.replace('.', File.separatorChar);
        String jarName = artifact + "-" + version + JAR_EXTENSION;
        return repo.resolve(groupPath).resolve(artifact).resolve(version).resolve(jarName);
    }

    public static void setSearchDirs(List<String> dirs) {
        searchDirs = dirs.stream().map(Paths::get).collect(java.util.stream.Collectors.toList());
    }

    private static List<Path> getSearchDirs() {
        if (searchDirs != null && !searchDirs.isEmpty()) {
            return searchDirs;
        }
        String home = System.getProperty("user.home");
        return List.of(Paths.get(home, ".m2", "repository"));
    }

    @Data
    @RequiredArgsConstructor
    @AllArgsConstructor
    public static class JarFile {
        private Path path;
        private String group;
        private String artifact;
        private List<String> versions;
        private List<Path> matched;

        public void search() {
            if (group == null || artifact == null || versions == null) {
                return;
            }
            if (matched == null) {
                matched = new ArrayList<>();
            }
            for (String ver : versions) {
                for (Path repo : getSearchDirs()) {
                    Path jarPath = resolveJarPath(repo, group, artifact, ver);
                    if (Files.exists(jarPath)) {
                        matched.add(jarPath);
                        break;
                    }
                }
            }
        }
    }
}
