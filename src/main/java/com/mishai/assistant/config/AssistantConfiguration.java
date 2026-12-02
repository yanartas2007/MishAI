package com.mishai.assistant.config;

import com.mishai.assistant.core.AgentLoop;
import com.mishai.assistant.core.ContextManager;
import com.mishai.assistant.core.InMemoryContextManager;
import com.mishai.assistant.core.instructions.AgentsMdLoader;
import com.mishai.assistant.core.token.*;
import com.mishai.assistant.memory.*;
import com.mishai.assistant.sandbox.ContainerExecutor;
import com.mishai.assistant.tools.shell.RunShellTool;
import org.springframework.core.io.ClassPathResource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import com.mishai.assistant.llm.LlmGateway;
import com.mishai.assistant.skills.SkillLoader;
import com.mishai.assistant.tools.SimpleToolRegistry;
import com.mishai.assistant.tools.ToolRegistry;
import com.mishai.assistant.tools.echo.EchoTool;
import com.mishai.assistant.tools.filesystem.EditFileTool;
import com.mishai.assistant.tools.filesystem.ListDirectoryTool;
import com.mishai.assistant.tools.filesystem.ReadFileTool;
import com.mishai.assistant.tools.filesystem.WriteFileTool;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Files;

@Configuration
@EnableConfigurationProperties(AssistantProperties.class)
public class AssistantConfiguration {

    @Bean
    public ToolRegistry toolRegistry(ReadFileTool readFileTool,
                                     WriteFileTool writeFileTool,
                                     EditFileTool editFileTool,
                                     ListDirectoryTool listDirectoryTool,
                                     ContainerExecutor executor, AssistantProperties properties) {
        SimpleToolRegistry registry = new SimpleToolRegistry();
        registry.register(new EchoTool());
        registry.register(readFileTool);
        registry.register(writeFileTool);
        registry.register(editFileTool);
        registry.register(listDirectoryTool);
        if (properties.sandbox().enabled()) registry.register(new RunShellTool(executor));
        return registry;
    }

    @Bean
    public TokenCounter tokenCounter(AssistantProperties properties) {
        var config = properties.agent().context();
        return switch (config.tokenizer()) {
            case "estimate" -> new EstimateTokenCounter();
            case "jtokkit" -> new JtokkitTokenCounter(config.encoding());
            default -> throw new IllegalArgumentException("Unknown tokenizer: " + config.tokenizer());
        };
    }

    @Bean
    public InMemoryContextManager contextManager(AssistantProperties properties, LlmGateway gateway,
                                                 TokenCounter counter) throws IOException {
        return new InMemoryContextManager(gateway, counter, properties.agent().context(),
                prompt("system"), prompt("summary"));
    }

    @Bean
    public ContainerExecutor containerExecutor(AssistantProperties properties) {
        return new ContainerExecutor(properties.sandbox());
    }

    @Bean
    public MemorySession memorySession(InMemoryContextManager context, LongTermMemory memory,
                                       LlmGateway gateway, AssistantProperties properties, org.springframework.core.env.Environment environment) throws IOException {
        boolean enabled = properties.memory().enabled() && !environment.matchesProfiles("dev-fake");
        return new MemorySession(context, memory, gateway, prompt("memory"), enabled);
    }

    private String prompt(String name) throws IOException {
        try (var in = new ClassPathResource("prompts/" + name + ".md").getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Bean
    public AgentLoop agentLoop(LlmGateway gateway,
                               ToolRegistry tools,
                               ContextManager context,
                               AssistantProperties properties) {
        return new AgentLoop(gateway, tools, context, properties.agent().maxIterations());
    }

    @Bean
    public ReadFileTool readFileTool(AssistantProperties properties) throws IOException {
        return new ReadFileTool(workspace(properties));
    }

    @Bean
    public WriteFileTool writeFileTool(AssistantProperties properties) throws IOException {
        return new WriteFileTool(workspace(properties));
    }

    @Bean
    public EditFileTool editFileTool(AssistantProperties properties) throws IOException {
        return new EditFileTool(workspace(properties));
    }

    @Bean
    public ListDirectoryTool listDirectoryTool(AssistantProperties properties) throws IOException {
        return new ListDirectoryTool(workspace(properties));
    }

    private Path workspace(AssistantProperties properties) throws IOException {
        Path directory = Path.of(properties.sandbox().workspace()).toAbsolutePath().normalize();
        Files.createDirectories(directory);
        if (!directory.toRealPath().equals(directory)) throw new IOException("Workspace must not use symbolic links");
        Path memory = Path.of(properties.memory().path()).toAbsolutePath().normalize();
        if (memory.startsWith(directory)) throw new IOException("Memory must be stored outside the agent workspace");
        return directory;
    }

    @Bean
    public AgentsMdLoader agentsMdLoader() {
        return new AgentsMdLoader(Path.of(".").toAbsolutePath().normalize());
    }

    @Bean
    public SkillLoader skillLoader() {
        return new SkillLoader(Path.of(".").toAbsolutePath().normalize());
    }
}