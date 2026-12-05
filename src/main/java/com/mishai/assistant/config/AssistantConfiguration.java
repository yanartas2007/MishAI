package com.mishai.assistant.config;

import com.mishai.assistant.core.AgentLoop;
import com.mishai.assistant.interfaces.shared.AgentTaskQueue;
import com.mishai.assistant.interfaces.telegram.TelegramBotRunner;
import com.mishai.assistant.skills.Skill;
import com.mishai.assistant.skills.SkillInstructionTool;
import com.mishai.assistant.tools.mcp.McpToolProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mishai.assistant.core.ContextManager;
import com.mishai.assistant.core.InMemoryContextManager;
import com.mishai.assistant.core.instructions.AgentsMdLoader;
import com.mishai.assistant.core.token.*;
import com.mishai.assistant.memory.*;
import com.mishai.assistant.sandbox.ContainerExecutor;
import com.mishai.assistant.tools.shell.RunShellTool;
import com.mishai.assistant.tools.web.WebSearchTool;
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
import org.springframework.web.reactive.function.client.WebClient;

import java.nio.file.Path;
import java.nio.file.Files;
import java.util.Map;

@Configuration
@EnableConfigurationProperties(AssistantProperties.class)
public class AssistantConfiguration {

    @Bean
    public ToolRegistry toolRegistry(ReadFileTool readFileTool,
                                     WriteFileTool writeFileTool,
                                     EditFileTool editFileTool,
                                     ListDirectoryTool listDirectoryTool,
                                     ContainerExecutor executor,
                                     AssistantProperties properties,
                                     McpToolProvider mcp,
                                     SkillLoader skillLoader,
                                     WebSearchTool webSearchTool) {
        SimpleToolRegistry registry = new SimpleToolRegistry();
        registry.register(new EchoTool());
        registry.register(readFileTool);
        registry.register(writeFileTool);
        registry.register(editFileTool);
        registry.register(listDirectoryTool);
        registry.register(webSearchTool);
        if (properties.sandbox().enabled()) registry.register(new RunShellTool(executor));

        Map<String, Skill> skills = skillLoader.loadSkills();
        if (!skills.isEmpty()) {
            registry.register(new SkillInstructionTool(skills));
        }
        mcp.tools().forEach(registry::register);
        return registry;
    }

    @Bean(destroyMethod = "close")
    public McpToolProvider mcpToolProvider(AssistantProperties properties, ObjectMapper mapper) {
        return new McpToolProvider(properties.mcp(), mapper);
    }

    @Bean(destroyMethod = "close")
    public AgentTaskQueue agentTaskQueue(AgentLoop agent, MemorySession session, AssistantProperties properties) {
        return new AgentTaskQueue(agent, session, properties.interfaces().queueCapacity());
    }

    @Bean(destroyMethod = "close")
    public TelegramBotRunner telegramBotRunner(AssistantProperties properties, AgentTaskQueue queue) {
        return new TelegramBotRunner(properties.interfaces().telegram(), queue);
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
    public InMemoryContextManager contextManager(AssistantProperties properties,
                                                 LlmGateway gateway,
                                                 TokenCounter counter,
                                                 AgentsMdLoader agentsMdLoader,
                                                 SkillLoader skillLoader) throws IOException {
        Map<String, Skill> skills = skillLoader.loadSkills();
        String skillsBlock = skills.isEmpty() ? "" :
                "\n\nДоступные навыки (перед использованием загрузи инструкцию через load_skill):\n" +
                        skills.values().stream()
                                .map(s -> "- " + s.name() + ": " + s.description())
                                .collect(java.util.stream.Collectors.joining("\n"));
        String base = prompt("system") + "\n\n" + agentsMdLoader.loadInstructionsFor(Path.of(".")) + skillsBlock;
        return new InMemoryContextManager(gateway, counter, properties.agent().context(),
                base, prompt("summary"));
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

    @Bean
    public WebSearchTool webSearchTool(WebClient.Builder builder, AssistantProperties props, ObjectMapper mapper) {
        return new WebSearchTool(builder, props.tools().webSearchBaseUrl(), mapper);
    }
}