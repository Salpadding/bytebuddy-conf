package org.example.agent.lib;

import java.io.File;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;

/**
 * Intercepts {@code DefaultBuildPluginManager.executeMojo(MavenSession, MojoExecution)}
 * and skips execution for goals matching the configured skip list.
 *
 * <p>Only active when the Maven invocation goals match {@code onlyForGoals} (e.g. "test"),
 * so that {@code mvnd cds:generate} still works normally.
 *
 * <p>When skipping a goal that registers compile source roots (like cds:generate),
 * the interceptor adds configured {@code addSourceRoots} to the project so compilation
 * can still find generated sources.
 *
 * <p>Configuration (via agent YAML options):
 * <pre>
 * options:
 *   onlyForGoals: ["test", "test-compile"]
 *   skip: ["cds-maven-plugin:install-node", "cds-maven-plugin:generate"]
 *   addSourceRoots: ["src/gen/java"]
 * </pre>
 */
public class MojoSkipInterceptor {

    private static final Map<String, Object> OPTIONS_MAP = new HashMap<>();
    private static final String ID = "mojoSkip";
    /** Track which MavenProject (by identity hash) already had source roots added. */
    private static int lastProjectHash = 0;

    private MojoSkipInterceptor() {}

    public static void setOptions(String id, Object options) {
        synchronized (OPTIONS_MAP) {
            OPTIONS_MAP.put(id, options);
        }
    }

    /**
     * Interceptor entry point.
     * args[0] = MavenSession, args[1] = MojoExecution.
     */
    @SuppressWarnings("unchecked")
    public static Object intercept(Object target, Method method, Object[] args, Callable<?> callable) throws Exception {
        if (args.length < 2 || args[0] == null || args[1] == null) {
            return callable.call();
        }

        Object session = args[0];
        List<String> sessionGoals = (List<String>) session.getClass().getMethod("getGoals").invoke(session);

        if (!matchesActiveGoals(sessionGoals)) {
            return callable.call();
        }

        Object mojoExecution = args[1];
        String artifactId = (String) mojoExecution.getClass().getMethod("getArtifactId").invoke(mojoExecution);
        String goal = (String) mojoExecution.getClass().getMethod("getGoal").invoke(mojoExecution);
        String key = artifactId + ":" + goal;

        if (getSkipSet().contains(key)) {
            System.out.println("[mojo-skip] Skipping " + key);
            addSourceRootsIfNeeded(session);
            return null;
        }

        return callable.call();
    }

    /**
     * Add compile source roots to the project so that skipping cds:generate
     * doesn't break compilation (the generated files already exist on disk).
     */
    private static void addSourceRootsIfNeeded(Object session) {
        List<String> roots = getStringList("addSourceRoots");
        if (roots.isEmpty()) {
            return;
        }
        try {
            Object project = session.getClass().getMethod("getCurrentProject").invoke(session);
            int projectHash = System.identityHashCode(project);
            if (projectHash == lastProjectHash) {
                return;
            }

            Method addSource = project.getClass().getMethod("addCompileSourceRoot", String.class);
            Method getBasedir = project.getClass().getMethod("getBasedir");
            File basedir = (File) getBasedir.invoke(project);

            for (String root : roots) {
                String absolutePath = new File(basedir, root).getAbsolutePath();
                addSource.invoke(project, absolutePath);
                System.out.println("[mojo-skip] Added compile source root: " + absolutePath);
            }
            lastProjectHash = projectHash;
        } catch (Exception e) {
            System.err.println("[mojo-skip] Failed to add source roots: " + e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private static boolean matchesActiveGoals(List<String> sessionGoals) {
        if (sessionGoals == null || sessionGoals.isEmpty()) {
            return false;
        }
        Set<String> activeGoals = getStringSet("onlyForGoals");
        if (activeGoals.isEmpty()) {
            return true;
        }
        for (String g : sessionGoals) {
            if (activeGoals.contains(g)) {
                return true;
            }
        }
        return false;
    }

    private static Set<String> getSkipSet() {
        return getStringSet("skip");
    }

    @SuppressWarnings("unchecked")
    private static Set<String> getStringSet(String key) {
        return new HashSet<>(getStringList(key));
    }

    @SuppressWarnings("unchecked")
    private static List<String> getStringList(String key) {
        Object options;
        synchronized (OPTIONS_MAP) {
            options = OPTIONS_MAP.get(ID);
        }
        if (!(options instanceof Map)) {
            return Collections.emptyList();
        }
        Object value = ((Map<String, Object>) options).get(key);
        if (!(value instanceof List)) {
            return Collections.emptyList();
        }
        return (List<String>) value;
    }
}
