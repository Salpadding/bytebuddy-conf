package org.example.bytebuddy.conf;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.dynamic.loading.ClassInjector;

import java.lang.instrument.Instrumentation;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AgentBuilderPatcherContext {
    private Instrumentation instrumentation;
    private AgentBuilder agentBuilder;
    private Configuration configuration;
    private ClassInjector.UsingUnsafe.Factory unsafeFactory;
}

