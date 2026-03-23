package org.example.agent.lib;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.SneakyThrows;

import java.io.File;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Callable;

public class CdsMojoInterceptor {
    public static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    public static final Map<String, Object> OPTIONS_MAP = new HashMap<>();

    static {
        System.out.println("classloader of " + CdsMojoInterceptor.class.getName() + " = " + CdsMojoInterceptor.class.getClassLoader());
    }

    public static Object nodejs(Object that, Method method, Object[] args, Callable<?> callable) throws Exception {
        Method delegateMethod = null;
        for (Method m : CdsMojoInterceptor.class.getMethods()) {
            if (m.getName().equals("onExecute")) {
                delegateMethod = m;
            }
        }
        if (delegateMethod == null) {
            return callable.call();
        }

        Object[] newArgs = new Object[args.length + 1];
        System.arraycopy(args, 0, newArgs, 1, args.length);
        newArgs[0] = callable;
        return delegateMethod.invoke(null, newArgs);
    }

    public static void setOptions(String id, Object options) {
        synchronized (OPTIONS_MAP) {
            OPTIONS_MAP.put(id, options);
        }
    }

    public static Object getOptions(String id) {
        synchronized (OPTIONS_MAP) {
            return OPTIONS_MAP.get(id);
        }
    }

    @SneakyThrows
    public static Object onExecute(Callable<?> callable, File workDir, File execFile, OutputStream outputStream,
                                   Map<String, String> additionalEnv, int[] exitValues, String... args) {
        String allArgs = String.join(" ", args);
        System.out.println(CdsMojoInterceptor.class.getName() + " onExecute args = " + allArgs + " execFile = " + execFile);
        return callable.call();
    }

    @SneakyThrows
    public static Object nodeTaskExecutor(Object that, Method method, Object[] args, Callable<?> callable) {
        Object options = getOptions("nodeTaskExecutor");
        JsonNode value = OBJECT_MAPPER.valueToTree(options);
        String cmdArgs = (String) args[0];

        System.out.println(CdsMojoInterceptor.class.getName() + " cmd args = " + cmdArgs);
        if (value != null && value.get("skipByPrefix") != null) {
            JsonNode prefix = value.get("skipByPrefix");
            for (int i = 0; i < prefix.size(); i++) {
                if (cmdArgs.startsWith(prefix.get(i).asText())) {
                    System.out.println(CdsMojoInterceptor.class.getName() + " skipByPrefix: " + cmdArgs);
                    return null;
                }
            }
        }

        Map<String, String> env = (Map<String, String>) args[1];
        System.out.println(CdsMojoInterceptor.class.getName() + " nodeTaskExecutor cmdArgs = " + cmdArgs);
        return callable.call();
    }
}
