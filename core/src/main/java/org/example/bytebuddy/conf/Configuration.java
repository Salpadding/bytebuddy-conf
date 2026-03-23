package org.example.bytebuddy.conf;

import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class Configuration {
    private Intercept[] intercepts;
    private Access[] access;
    private Boolean disable;
    private Map<String, String> properties;

    private Boolean retransform;
    private String[] readEdgeFromAndTo;
    private String ignore;
    private Enhancement[] enhancements;
    private String[] agentClasspath;
    private JarSearch.JarFile[] bootClasspath;
    private String premainClass;

    @Data
    public static class Enhancement {
        private String className;
        private String visitorClass;
        private Boolean disable;
    }

    @Data
    public static class Intercept {
        private String[] types;
        private String[] methods;
        private List<List<String>> signatures;
        private String intercept;
        private Boolean disable;
        private String classLoader;
        private Object options;
        private String id;

        public boolean matchesSignature(List<String> parameterTypes) {
            if (signatures == null || signatures.isEmpty()) {
                return true;
            }
            for (List<String> signature : signatures) {
                if (signature.equals(parameterTypes)) {
                    return true;
                }
            }
            return false;
        }
    }

    @Data
    public static class Access {
        private String type;
        private String[] fields;
        private Boolean disable;
    }
}
