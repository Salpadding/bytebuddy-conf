package org.example.bytebuddy.conf;

/**
 * Centralized logging utility for the agent framework.
 */
public final class AgentLogger {

    private AgentLogger() {
        // Utility class
    }

    public static void log(Class<?> source, String message) {
        System.out.println(source.getName() + ": " + message);
    }

    public static void log(String message) {
        System.out.println(message);
    }
}
