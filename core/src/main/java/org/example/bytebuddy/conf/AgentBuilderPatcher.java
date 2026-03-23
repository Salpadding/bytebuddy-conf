package org.example.bytebuddy.conf;

public interface AgentBuilderPatcher {
    void patch(AgentBuilderPatcherContext context);
}
