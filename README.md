# bytebuddy-conf

Java agent for dynamic bytecode modification of Maven builds using ByteBuddy and YAML configuration.

## Overview

This project provides a flexible Java agent framework that allows you to:
- Intercept and modify method execution using ByteBuddy
- Configure class/method interception via YAML
- Dynamically inject classpath and bootstrap classpath entries
- Skip Maven Mojo execution based on configuration
- Apply field access transformations

## Quick Start

### 1. Build the Agent

```bash
make dist
```

This creates `core/target/bytebuddy-conf.jar`

### 2. Create Configuration

Create an `agent.yaml` file with your interceptor rules:

```yaml
retransform: true
ignore: net.bytebuddy.

intercepts:
  - types: ["sun.net.spi.DefaultProxySelector"]
    methods: ["select"]
    intercept: "org.example.bytebuddy.conf.ExampleInterceptor#select"
    signatures:
      - ["java.net.URI"]
    disable: false
    classLoader: system
```

### 3. Run with Agent

```bash
java -javaagent:core/target/bytebuddy-conf.jar \
     -Dorg.example.bytebuddy.conf.config=/path/to/agent.yaml \
     -Dorg.example.bytebuddy.conf.jar-search-dirs=/path/to/m2/repository \
     YourMainClass
```

## YAML Configuration Reference

### Top-Level Configuration

```yaml
# Enable class retransformation (required for modifying already-loaded classes)
retransform: true

# Ignore pattern - skip instrumentation for matching classes
ignore: "net.bytebuddy."

# Disable all instrumentation
disable: false

# System properties to set when agent starts
properties:
  my.custom.property: "value"

# Other advanced options
useInstrumentation: false
folder: "./generated"
readEdgeFromAndTo: ["java.base"]
premainClass: "org.example.bytebuddy.conf.Premain"

# Classpath entries to add to agent classloader
agentClasspath:
  - "/path/to/lib1.jar"
  - "/path/to/lib2.jar"

# JARs to add to bootstrap classloader
bootClasspath:
  - path: "/path/to/lib.jar"
  - group: "org.example"
    artifact: "my-lib"
    versions: ["1.0.0", "1.0.1"]
```

### Intercepts - Method Interception

The `intercepts` section defines which methods to intercept and which interceptor class to use.

```yaml
intercepts:
  - # Target classes (can specify multiple)
    types:
      - "sun.net.spi.DefaultProxySelector"
      - "com.example.MyClass"

    # Methods to intercept by name
    methods:
      - "select"
      - "process"

    # Method signatures to match (optional, defaults to match all)
    # Each signature is an ordered list of parameter types
    signatures:
      - ["java.net.URI"]                    # Method with one URI parameter
      - ["java.lang.String", "int"]         # Method with String and int parameters
      - []                                  # Parameterless method

    # Interceptor class and method in format: "package.ClassName#methodName"
    # The method signature must be:
    #   public static Object methodName(Object target, Method method,
    #                                    Object[] args, Callable<?> callable)
    intercept: "org.example.bytebuddy.conf.ExampleInterceptor#select"

    # Optional: Configuration ID for accessing options
    id: "myInterceptor"

    # Optional: Options passed to the interceptor
    options:
      key1: "value1"
      key2: 123

    # Disable this intercept without removing it
    disable: false

    # ClassLoader scope: "system" or "app"
    classLoader: "system"

    # Optional: Assure read edges for module system (Java 9+)
    assureReadEdge: ["java.base"]
```

### Example Interceptor Implementation

```java
public class ExampleInterceptor {

    public static Object select(Object target, Method method,
                               Object[] args, Callable<?> callable) throws Exception {
        // Get configuration options
        Object options = Delegate.getOptions("myInterceptor");

        System.out.println("Intercepting: " + method.getName());

        // Call the original method
        return callable.call();
    }
}
```

### Access Transformations

Modify field access (make public/private, etc).

```yaml
access:
  - # Target class
    type: "com.example.MyClass"

    # Fields to transform
    fields:
      - "privateField"
      - "protectedField"

    # Configuration options
    retransform: true
    useInstrumentation: false

    # Disable this transformation
    disable: false

    # Optional: Generate class files to a folder
    folder: "./generated"

    # Optional: Adjust read edges for generated code
    adjustReadEdge: true
    assureReadEdge: ["java.base"]
```

### Enhancements

Apply custom bytecode transformations using visitor classes.

```yaml
enhancements:
  - # Target class to enhance
    className: "com.example.MyClass"

    # Custom visitor class for bytecode manipulation
    # Must implement org.objectweb.asm.ClassVisitor
    visitorClass: "com.example.MyClassVisitor"

    # Disable this enhancement
    disable: false
```

## Special YAML Directives

You can also use special directives in YAML for classpath configuration:

```yaml
#!cp+=/path/to/lib.jar
#!cp+=/another/lib.jar
#!bootcp+=/bootstrap/lib.jar

retransform: true
# ... other config
```

These directives are parsed before YAML parsing and added to the respective classpaths.

## System Properties

Control agent behavior via system properties:

| Property | Default | Description |
|----------|---------|-------------|
| `org.example.bytebuddy.conf.config` | Auto-detect from classpath | Path to agent YAML config file |
| `org.example.bytebuddy.conf.jar-search-dirs` | `${user.home}/.m2/repository` | Directories to search for dependencies |

Example:
```bash
java -Dorg.example.bytebuddy.conf.config=/etc/agent.yaml \
     -Dorg.example.bytebuddy.conf.jar-search-dirs=/custom/m2 \
     -javaagent:bytebuddy-conf.jar \
     com.example.App
```

## Maven Integration

### Setup for Maven Project

1. Copy `bytebuddy-conf.jar` to `.mvn/lib/` in your project:
```bash
mkdir -p .mvn/lib
cp core/target/bytebuddy-conf.jar .mvn/lib/
```

2. Create `.mvn/extensions.xml`:
```xml
<extensions xmlns="http://maven.apache.org/EXTENSIONS/1.0.0"
            xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
            xsi:schemaLocation="http://maven.apache.org/EXTENSIONS/1.0.0
                                http://maven.apache.org/xsd/extensions-1.0.0.xsd">
</extensions>
```

3. Create `.mvn/agent.yaml` with your configuration

4. Configure in `.mvn/maven.config`:
```
-javaagent:.mvn/lib/bytebuddy-conf.jar
-Dorg.example.bytebuddy.conf.config=.mvn/agent.yaml
```

### Skip Maven Mojo Example

Use the built-in `MojoSkipInterceptor` to skip specific Maven plugin goals:

```yaml
retransform: true

intercepts:
  - types: ["org.apache.maven.plugin.internal.DefaultBuildPluginManager"]
    methods: ["executeMojo"]
    intercept: "org.example.agent.lib.MojoSkipInterceptor#intercept"
    id: "mojoSkip"
    options:
      onlyForGoals: ["test", "test-compile"]
      skip: ["cds-maven-plugin:install-node", "cds-maven-plugin:generate"]
      addSourceRoots: ["src/gen/java"]
    classLoader: "app"
```

The `MojoSkipInterceptor` supports these options:

| Option | Type | Description |
|--------|------|-------------|
| `onlyForGoals` | List<String> | Only apply skipping when these Maven goals are active |
| `skip` | List<String> | Maven plugin goals to skip (format: `artifactId:goal`) |
| `addSourceRoots` | List<String> | Source directories to add to project when skipping |

## Architecture

### Core Components

- **PremainLoader**: Bootstrap loader that initializes the agent before JVM fully starts
- **Configuration**: Data model for YAML configuration
- **AgentBuilderPatcher**: Interface for applying bytecode transformations
- **AgentBuilderPatcherImpl**: Implementation of bytecode transformation logic
- **Delegate**: Runtime access point for interceptor classes
- **JarSearch**: Searches for dependencies in Maven/Gradle repositories

### Execution Flow

1. JVM starts with `-javaagent` flag
2. `PremainLoader.premain()` is called
3. Configuration is loaded from YAML file
4. External dependencies (ByteBuddy, SnakeYAML) are discovered
5. `Premain.premain()` is invoked with loaded configuration
6. Bytecode transformations are applied via ByteBuddy
7. Interceptor rules are registered
8. Classes are instrumented at load/retransform time

## Configuration Best Practices

1. **Use module filters**: Add `ignore` pattern to exclude framework classes
   ```yaml
   ignore: "net.bytebuddy\\.|java\\.|sun\\."
   ```

2. **Specific signatures**: Always specify method signatures to avoid unintended matches
   ```yaml
   signatures:
     - ["java.lang.String"]
     - ["java.lang.String", "int"]
   ```

3. **Disable for testing**: Add `disable: true` during development
   ```yaml
   disable: false  # Set to true to disable all transformations
   ```

4. **Log interceptor activity**: Print to stdout for debugging
   ```java
   System.out.println("[MyInterceptor] Called with: " + Arrays.toString(args));
   ```

## Troubleshooting

### Configuration not found
```
org.example.bytebuddy.conf.config system property not set or file not found
```
**Solution**: Set system property to absolute path of agent.yaml

### ClassNotFoundException in interceptor
```
java.lang.ClassNotFoundException: org.example.bytebuddy.conf.ExampleInterceptor
```
**Solution**: Ensure interceptor class is in agent classpath, add via `agentClasspath` in config

### Method not being intercepted
1. Check `disable: true` is not set
2. Verify class name matches exactly (use fully qualified name)
3. Verify method name is correct
4. Ensure signature matches if specified
5. Check `classLoader` setting (system vs app)

### Performance issues
- Minimize number of intercepts
- Use specific class matchers instead of wildcards
- Avoid retransformation of large class hierarchies


