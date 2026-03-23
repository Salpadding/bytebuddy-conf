package org.example.bytebuddy.conf;

import lombok.SneakyThrows;
import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.implementation.MethodDelegation;
import net.bytebuddy.matcher.ElementMatcher;
import net.bytebuddy.matcher.ElementMatchers;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.example.bytebuddy.conf.AgentLogger.log;
import static org.example.bytebuddy.conf.Constants.INTERCEPT_SEPARATOR;

/**
 * Implementation of AgentBuilderPatcher that applies bytecode transformations
 * based on configuration settings.
 */
public class AgentBuilderPatcherImpl implements AgentBuilderPatcher {

    @Override
    @SneakyThrows
    public void patch(AgentBuilderPatcherContext context) {
        AgentBuilder agentBuilder = context.getAgentBuilder();
        Configuration config = context.getConfiguration();

        agentBuilder = configureRetransformation(agentBuilder, config);
        agentBuilder = configureInjectionStrategy(agentBuilder, context);
        agentBuilder = configureReadEdges(agentBuilder, config, context);
        agentBuilder = configureIgnorePattern(agentBuilder, config);

        agentBuilder = applyIntercepts(agentBuilder, config);
        agentBuilder = applyAccessTransformations(agentBuilder, config);
        agentBuilder = applyEnhancements(agentBuilder, config);

        context.setAgentBuilder(agentBuilder);
    }

    private AgentBuilder configureRetransformation(AgentBuilder agentBuilder, Configuration config) {
        if (Boolean.TRUE.equals(config.getRetransform())) {
            log(Premain.class, "retransformation enabled");
            return agentBuilder.with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
        }
        return agentBuilder;
    }

    private AgentBuilder configureInjectionStrategy(AgentBuilder agentBuilder, AgentBuilderPatcherContext context) {
        return agentBuilder.with(
            new AgentBuilder.InjectionStrategy.UsingUnsafe.OfFactory(context.getUnsafeFactory())
        );
    }

    @SneakyThrows
    private AgentBuilder configureReadEdges(AgentBuilder agentBuilder, Configuration config,
                                            AgentBuilderPatcherContext context) {
        if (config.getReadEdgeFromAndTo() == null) {
            return agentBuilder;
        }

        for (String className : config.getReadEdgeFromAndTo()) {
            agentBuilder = agentBuilder.assureReadEdgeTo(
                context.getInstrumentation(),
                Class.forName(className)
            );
        }
        return agentBuilder;
    }

    private AgentBuilder configureIgnorePattern(AgentBuilder agentBuilder, Configuration config) {
        String ignorePattern = config.getIgnore();
        if (ignorePattern != null && !ignorePattern.isEmpty()) {
            log(Premain.class, "ignore " + ignorePattern);
            return agentBuilder.ignore(ElementMatchers.named(ignorePattern));
        }
        return agentBuilder;
    }

    private AgentBuilder applyIntercepts(AgentBuilder agentBuilder, Configuration config) {
        List<Configuration.Intercept> intercepts = Optional.ofNullable(config.getIntercepts())
            .map(Arrays::asList)
            .orElse(Collections.emptyList());

        for (Configuration.Intercept intercept : intercepts) {
            if (Boolean.TRUE.equals(intercept.getDisable())) {
                log(Premain.class, "skip disabled intercept " + String.join(",", intercept.getTypes()));
                continue;
            }
            agentBuilder = patchIntercept(agentBuilder, intercept);
        }
        return agentBuilder;
    }

    private AgentBuilder applyAccessTransformations(AgentBuilder agentBuilder, Configuration config) {
        List<Configuration.Access> accessList = Optional.ofNullable(config.getAccess())
            .map(Arrays::asList)
            .orElse(Collections.emptyList());

        for (Configuration.Access access : accessList) {
            if (Boolean.TRUE.equals(access.getDisable())) {
                continue;
            }
            agentBuilder = patchAccess(agentBuilder, access);
        }
        return agentBuilder;
    }

    private AgentBuilder applyEnhancements(AgentBuilder agentBuilder, Configuration config) {
        List<Configuration.Enhancement> enhancements = Optional.ofNullable(config.getEnhancements())
            .map(Arrays::asList)
            .orElse(Collections.emptyList());

        for (Configuration.Enhancement enhancement : enhancements) {
            if (Boolean.TRUE.equals(enhancement.getDisable())) {
                continue;
            }
            agentBuilder = patchEnhancement(agentBuilder, enhancement);
        }
        return agentBuilder;
    }

    private AgentBuilder patchIntercept(AgentBuilder agentBuilder, Configuration.Intercept intercept) {
        String interceptSpec = intercept.getIntercept();
        String[] parts = interceptSpec.split(INTERCEPT_SEPARATOR);
        String delegateClass = parts[0];
        String delegateMethod = parts[1];

        log(Premain.class, "create intercept types = " + String.join(",", intercept.getTypes())
            + "  intercept = " + interceptSpec);

        Delegate delegate = new Delegate(
            delegateClass,
            delegateMethod,
            intercept.getClassLoader(),
            intercept.getId(),
            intercept.getOptions()
        );

        return agentBuilder
            .type(ElementMatchers.namedOneOf(intercept.getTypes()))
            .transform((builder, typeDescription, classLoader, module, domain) ->
                builder.method(createMethodMatcher(intercept))
                    .intercept(MethodDelegation.to(delegate))
            );
    }

    private ElementMatcher<MethodDescription> createMethodMatcher(Configuration.Intercept intercept) {
        ElementMatcher.Junction<MethodDescription> matcher = ElementMatchers.namedOneOf(intercept.getMethods());
        if (intercept.getSignatures() != null && !intercept.getSignatures().isEmpty()) {
            matcher = matcher.and(method -> {
                List<String> paramTypes = method.getParameters().asTypeList().asErasures().stream()
                    .map(type -> type.getTypeName())
                    .toList();
                return intercept.matchesSignature(paramTypes);
            });
        }
        return matcher;
    }

    private AgentBuilder patchAccess(AgentBuilder agentBuilder, Configuration.Access access) {
        return agentBuilder
            .type(ElementMatchers.named(access.getType()))
            .transform((builder, typeDescription, classLoader, module, domain) ->
                builder.visit(new DeFinalVisitorWrapper(access.getFields()))
            );
    }

    private AgentBuilder patchEnhancement(AgentBuilder agentBuilder, Configuration.Enhancement enhancement) {
        return agentBuilder
            .type(ElementMatchers.named(enhancement.getClassName()))
            .transform((builder, typeDescription, classLoader, module, domain) ->
                builder.visit(new EnhancementVisitorWrapper(enhancement.getVisitorClass()))
            );
    }
}
