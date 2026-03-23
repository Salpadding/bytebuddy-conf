package org.example.bytebuddy.conf;

import net.bytebuddy.implementation.bind.annotation.AllArguments;
import net.bytebuddy.implementation.bind.annotation.Origin;
import net.bytebuddy.implementation.bind.annotation.RuntimeType;
import net.bytebuddy.implementation.bind.annotation.SuperCall;
import net.bytebuddy.implementation.bind.annotation.This;

import java.lang.reflect.Method;
import java.util.concurrent.Callable;

import static org.example.bytebuddy.conf.Constants.*;

/**
 * ByteBuddy delegate that intercepts method calls and forwards them to user-defined interceptors.
 * This class is injected into the bootstrap classloader to enable interception of system classes.
 */
public class Delegate {

    public static ClassLoader defaultClassLoader;
    public static ClassLoader agentClassLoader;

    private final String delegateClass;
    private final String delegateMethod;
    private final String classLoaderType;
    private final String id;
    private final Object options;

    private Class<?> loadedClass;
    private Method loadedMethod;

    public Delegate(String delegateClass, String delegateMethod, String classLoaderType, String id, Object options) {
        System.out.println("create delegate class: " + delegateClass + " method: " + delegateMethod
            + " classLoader: " + classLoaderType + " id: " + id);
        this.delegateClass = delegateClass;
        this.delegateMethod = delegateMethod;
        this.classLoaderType = classLoaderType;
        this.id = id;
        this.options = options;
    }

    @RuntimeType
    public Object interceptInstance(@This Object target,
                                    @Origin Method method,
                                    @AllArguments Object[] args,
                                    @SuperCall Callable<?> callable) throws Exception {
        initializeIfNeeded();
        return loadedMethod.invoke(null, target, method, args, callable);
    }

    @RuntimeType
    public Object interceptStatic(@Origin Method method,
                                  @AllArguments Object[] args,
                                  @SuperCall Callable<?> callable) throws Exception {
        return interceptInstance(null, method, args, callable);
    }

    private void initializeIfNeeded() throws Exception {
        if (loadedClass == null) {
            loadedClass = resolveClassLoader().loadClass(delegateClass);
            trySetOptions();
        }
        if (loadedMethod == null) {
            loadedMethod = loadedClass.getDeclaredMethod(
                delegateMethod,
                Object.class, Method.class, Object[].class, Callable.class
            );
        }
    }

    private void trySetOptions() {
        try {
            Method setter = loadedClass.getMethod("setOptions", String.class, Object.class);
            setter.invoke(null, id, options);
        } catch (NoSuchMethodException ignored) {
            // Interceptor doesn't support options - this is fine
        } catch (Exception e) {
            System.out.println("Warning: failed to set options on " + delegateClass + ": " + e.getMessage());
        }
    }

    private ClassLoader resolveClassLoader() {
        System.out.println("load class " + delegateClass + " by " + classLoaderType);

        if (classLoaderType == null) {
            return defaultClassLoader != null ? defaultClassLoader : Thread.currentThread().getContextClassLoader();
        }

        return switch (classLoaderType) {
            case CLASSLOADER_SYSTEM -> ClassLoader.getSystemClassLoader();
            case CLASSLOADER_CONTEXT -> Thread.currentThread().getContextClassLoader();
            case CLASSLOADER_AGENT -> agentClassLoader;
            default -> defaultClassLoader != null ? defaultClassLoader : Thread.currentThread().getContextClassLoader();
        };
    }
}
