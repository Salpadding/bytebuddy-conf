package org.example.bytebuddy.conf;

import lombok.SneakyThrows;
import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.dynamic.loading.ClassInjector;

import java.lang.instrument.Instrumentation;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.example.bytebuddy.conf.AgentLogger.log;
import static org.example.bytebuddy.conf.Constants.DELEGATE_CLASS_NAME;

/**
 * Main instrumentation orchestrator for the Java agent.
 * Handles class injection and agent configuration.
 */
public class Premain {

    private Premain() {
        // Utility class
    }

    public static void premain(String agentArgs, Instrumentation inst) {
        log(Premain.class, "context class loader = " + Thread.currentThread().getContextClassLoader());
        log(Premain.class, "Premain class loader = " + Premain.class.getClassLoader());
        Thread.currentThread().setContextClassLoader(Premain.class.getClassLoader());
        Configuration configuration = PremainLoader.getConfiguration();

        int interceptCount = Optional.ofNullable(configuration.getIntercepts())
            .map(arr -> arr.length)
            .orElse(0);
        log(Premain.class, "configuration loaded, number of intercepts = " + interceptCount);

        instrument(configuration, inst);
        redefineModule(inst);
    }

    @SneakyThrows
    public static void redefineModule(Instrumentation inst) {
        Map<String, Set<Module>> extraOpen = new HashMap<>();
        Module delegateModule = Class.forName(DELEGATE_CLASS_NAME).getModule();

        for (String packageName : Object.class.getModule().getPackages()) {
            extraOpen.put(packageName, Collections.singleton(delegateModule));
        }

        inst.redefineModule(
            Object.class.getModule(),
            Collections.emptySet(),
            Collections.emptyMap(),
            extraOpen,
            Collections.emptySet(),
            Collections.emptyMap()
        );
    }

    @SneakyThrows
    public static void instrument(Configuration config, Instrumentation inst) {
        if (Boolean.TRUE.equals(config.getDisable())) {
            log(Premain.class, "instrument is disabled");
            return;
        }

        applySystemProperties(config);

        AgentBuilder agentBuilder = new AgentBuilder.Default();
        ClassInjector.UsingUnsafe.Factory unsafeFactory = injectUsingUnsafe(inst);

        AgentBuilderPatcherContext ctx = new AgentBuilderPatcherContext(inst, agentBuilder, config, unsafeFactory);

        verifyDelegateInjection();
        Delegate.agentClassLoader = PremainLoader.getAgentClassLoader();

        new AgentBuilderPatcherImpl().patch(ctx);
        ctx.getAgentBuilder().installOn(inst);
    }

    private static void applySystemProperties(Configuration config) {
        if (config.getProperties() == null) {
            return;
        }
        config.getProperties().forEach((key, value) -> {
            log(Premain.class, "setting system property: " + key + "=" + value);
            System.setProperty(key, value);
        });
    }

    @SneakyThrows
    private static void verifyDelegateInjection() {
        Class<?> delegateClass = Class.forName(DELEGATE_CLASS_NAME);

        if (delegateClass.getClassLoader() != null) {
            log(Premain.class, "failed to inject class " + DELEGATE_CLASS_NAME + " into bootstrap class loader");
        }

        for (Method method : delegateClass.getDeclaredMethods()) {
            if ("interceptInstance".equals(method.getName()) && method.getAnnotations().length == 0) {
                log(Premain.class, "failed to inject class " + DELEGATE_CLASS_NAME + " annotation not found");
            }
        }
    }

    @SneakyThrows
    public static ClassInjector.UsingUnsafe.Factory injectUsingUnsafe(Instrumentation inst) {
        byte[] classData = Premain.class.getClassLoader()
            .getResourceAsStream(DELEGATE_CLASS_NAME.replace('.', '/') + ".class")
            .readAllBytes();

        ClassInjector.UsingUnsafe.Factory factory = ClassInjector.UsingUnsafe.Factory.resolve(inst);
        factory.make(null, null).injectRaw(
            Collections.singletonMap(DELEGATE_CLASS_NAME, classData)
        );
        return factory;
    }
}
