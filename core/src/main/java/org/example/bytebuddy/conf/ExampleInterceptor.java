package org.example.bytebuddy.conf;

import java.lang.reflect.Method;
import java.util.concurrent.Callable;

import static org.example.bytebuddy.conf.AgentLogger.log;

/**
 * Example interceptor demonstrating how to implement method interception.
 * Interceptor methods must be static and follow the signature:
 * (Object target, Method method, Object[] args, Callable<?> callable)
 */
public class ExampleInterceptor {

    private ExampleInterceptor() {
        // Utility class
    }

    /**
     * Example interceptor that logs the call and invokes the original method.
     */
    public static Object select(Object target, Method method, Object[] args, Callable<?> callable) throws Exception {
        log(ExampleInterceptor.class, "intercepted " + method.getName()
            + " via " + ExampleInterceptor.class.getClassLoader().getClass().getName());
        return callable.call();
    }

    /**
     * No-op interceptor that suppresses the original method call.
     */
    public static Object nop(Object target, Method method, Object[] args, Callable<?> callable) {
        return null;
    }
}
