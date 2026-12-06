package com.mishai.assistant.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mishai.assistant.core.AgentLoop;
import com.mishai.assistant.core.ContextManager;
import com.mishai.assistant.core.InMemoryContextManager;
import com.mishai.assistant.core.instructions.AgentsMdLoader;
import com.mishai.assistant.core.token.*;
import com.mishai.assistant.interfaces.shared.AgentTaskQueue;
import com.mishai.assistant.interfaces.telegram.TelegramBotRunner;
import com.mishai.assistant.llm.LlmGateway;
import com.mishai.assistant.memory.*;
import com.mishai.assistant.observability.TokenUsageTracker;
import com.mishai.assistant.sandbox.ContainerExecutor;
import com.mishai.assistant.skills.Skill;
import com.mishai.assistant.skills.SkillInstructionTool;
import com.mishai.assistant.skills.SkillLoader;
import com.mishai.assistant.tools.SimpleToolRegistry;
import com.mishai.assistant.tools.ToolRegistry;
import com.mishai.assistant.tools.calendar.IcsCalendarTool;
import com.mishai.assistant.tools.echo.EchoTool;
import com.mishai.assistant.tools.filesystem.*;
import com.mishai.assistant.tools.github.*;
import com.mishai.assistant.tools.marketplace.MarketplaceSearchTool;
import com.mishai.assistant.tools.mcp.McpToolProvider;
import com.mishai.assistant.tools.reminders.*;
import com.mishai.assistant.tools.shell.RunShellTool;
import com.mishai.assistant.tools.web.WebSearchTool;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.reactive.function.client.WebClient;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

@Configuration
@EnableConfigurationProperties(AssistantProperties.class)
public class AssistantConfiguration {

    @Bean
    public ToolRegistry toolRegistry(
            ReadFileTool readFileTool, WriteFileTool writeFileTool,
            EditFileTool editFileTool, ListDirectoryTool listDirectoryTool,
            WebSearchTool webSearchTool,
            SetReminderTool setReminderTool, ListRemindersTool listRemindersTool,
            CancelReminderTool cancelReminderTool,
            GithubListIssuesTool githubListIssuesTool,
            GithubCreateIssueTool githubCreateIssueTool,
            GithubPrStatusTool githubPrStatusTool,
            @Qualifier("personalCalendarTool") IcsCalendarTool personalCalendar,
            @Qualifier("externalCalendarTool") IcsCalendarTool externalCalendar,
            ContainerExecutor executor, AssistantProperties properties,
            McpToolProvider mcp, SkillLoader skillLoader,
            MarketplaceSearchTool marketplaceSearchTool) {

        SimpleToolRegistry registry = new SimpleToolRegistry();
        registry.register(new EchoTool());
        registry.register(readFileTool);
        registry.register(writeFileTool);
        registry.register(editFileTool);
        registry.register(listDirectoryTool);
        registry.register(webSearchTool);
        registry.register(setReminderTool);
        registry.register(listRemindersTool);
        registry.register(cancelReminderTool);
        registry.register(marketplaceSearchTool);

        if (!properties.tools().githubToken().isBlank()) {
            registry.register(githubListIssuesTool);
            registry.register(githubCreateIssueTool);
            registry.register(githubPrStatusTool);
        }
        registry.register(personalCalendar);
        if (!properties.tools().externalCalendarUrl().isBlank()) {
            registry.register(externalCalendar);
        }
        if (properties.sandbox().enabled()) {
            registry.register(new RunShellTool(executor));
        }

        Map<String, Skill> skills = skillLoader.loadSkills();
        if (!skills.isEmpty()) registry.register(new SkillInstructionTool(skills));
        mcp.tools().forEach(registry::register);
        return registry;
    }

    @Bean
    public WebSearchTool webSearchTool(WebClient.Builder builder, AssistantProperties props, ObjectMapper mapper) {
        return new WebSearchTool(builder, props.tools().webSearchBaseUrl(), mapper);
    }

    @Bean(destroyMethod = "close")
    public ReminderService reminderService(AssistantProperties props, ObjectMapper mapper) {
        return new ReminderService(Path.of(props.tools().remindersFile()).toAbsolutePath().normalize(), mapper);
    }

    @Bean public SetReminderTool setReminderTool(ReminderService s) { return new SetReminderTool(s); }
    @Bean public ListRemindersTool listRemindersTool(ReminderService s) { return new ListRemindersTool(s); }
    @Bean public CancelReminderTool cancelReminderTool(ReminderService s) { return new CancelReminderTool(s); }

    @Bean
    public IcsCalendarTool personalCalendarTool(AssistantProperties props) {
        Path file = Path.of(props.tools().calendarFile()).toAbsolutePath().normalize();
        return new IcsCalendarTool(
                () -> {
                    if (!Files.exists(file)) throw new IOException("Calendar file not found: " + file);
                    return Files.newInputStream(file);
                },
                "calendar_upcoming",
                "События из личного календаря (ICS) на N дней вперёд.");
    }

    @Bean
    public IcsCalendarTool externalCalendarTool(AssistantProperties props, WebClient.Builder builder) {
        String url = props.tools().externalCalendarUrl();
        WebClient client = builder.build();
        return new IcsCalendarTool(
                () -> {
                    if (url == null || url.isBlank()) throw new IOException("External calendar not configured");
                    byte[] bytes = client.get().uri(url).retrieve()
                            .bodyToMono(byte[].class)
                            .block(Duration.ofSeconds(15));
                    if (bytes == null || bytes.length == 0) throw new IOException("Empty calendar response");
                    return new ByteArrayInputStream(bytes);
                },
                "schedule_upcoming",
                "События из внешнего календаря (расписание) на N дней вперёд.");
    }

    @Bean
    public GithubClient githubClient(WebClient.Builder builder, AssistantProperties props) {
        return new GithubClient(builder, props.tools().githubToken());
    }

    @Bean public GithubListIssuesTool githubListIssuesTool(GithubClient c) { return new GithubListIssuesTool(c); }
    @Bean public GithubCreateIssueTool githubCreateIssueTool(GithubClient c) { return new GithubCreateIssueTool(c); }
    @Bean public GithubPrStatusTool githubPrStatusTool(GithubClient c) { return new GithubPrStatusTool(c); }

    @Bean(destroyMethod = "close")
    public McpToolProvider mcpToolProvider(AssistantProperties properties, ObjectMapper mapper) {
        return new McpToolProvider(properties.mcp(), mapper);
    }

    @Bean(destroyMethod = "close")
    public AgentTaskQueue agentTaskQueue(AgentLoop agent, MemorySession session, AssistantProperties properties) {
        return new AgentTaskQueue(agent, session, properties.interfaces().queueCapacity());
    }

    @Bean(destroyMethod = "close")
    public TelegramBotRunner telegramBotRunner(AssistantProperties properties, AgentTaskQueue queue,
                                               TokenUsageTracker usageTracker, ToolRegistry tools) {
        return new TelegramBotRunner(properties.interfaces().telegram(), queue, usageTracker, tools);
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
                                                 TokenCounter counter, AgentsMdLoader agentsMdLoader,
                                                 SkillLoader skillLoader) throws IOException {
        Map<String, Skill> skills = skillLoader.loadSkills();
        StringBuilder skillsBlock = new StringBuilder();
        if (!skills.isEmpty()) {
            skillsBlock.append("\n\nДоступные навыки (перед использованием загрузи инструкцию через load_skill):\n");
            skills.values().forEach(s -> skillsBlock.append("- ")
                    .append(s.name()).append(": ").append(s.description()).append("\n"));
        }
        String base = prompt("system") + "\n\n"
                + agentsMdLoader.loadInstructionsFor(Path.of(".")) + skillsBlock;
        return new InMemoryContextManager(gateway, counter, properties.agent().context(),
                base, prompt("summary"));
    }

    @Bean
    public ContainerExecutor containerExecutor(AssistantProperties properties) {
        return new ContainerExecutor(properties.sandbox());
    }

    @Bean
    public MemorySession memorySession(InMemoryContextManager context, LongTermMemory memory,
                                       LlmGateway gateway, AssistantProperties properties,
                                       org.springframework.core.env.Environment environment) throws IOException {
        boolean enabled = properties.memory().enabled() && !environment.matchesProfiles("dev-fake");
        return new MemorySession(context, memory, gateway, prompt("memory"), enabled);
    }

    private String prompt(String name) throws IOException {
        try (var in = new ClassPathResource("prompts/" + name + ".md").getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Bean
    public AgentLoop agentLoop(LlmGateway gateway, ToolRegistry tools, ContextManager context,
                               AssistantProperties properties) {
        return new AgentLoop(gateway, tools, context, properties.agent().maxIterations());
    }

    @Bean public ReadFileTool readFileTool(AssistantProperties p) throws IOException { return new ReadFileTool(workspace(p)); }
    @Bean public WriteFileTool writeFileTool(AssistantProperties p) throws IOException { return new WriteFileTool(workspace(p)); }
    @Bean public EditFileTool editFileTool(AssistantProperties p) throws IOException { return new EditFileTool(workspace(p)); }
    @Bean public ListDirectoryTool listDirectoryTool(AssistantProperties p) throws IOException { return new ListDirectoryTool(workspace(p)); }

    private Path workspace(AssistantProperties properties) throws IOException {
        Path directory = Path.of(properties.sandbox().workspace()).toAbsolutePath().normalize();
        Files.createDirectories(directory);
        if (!directory.toRealPath().equals(directory)) throw new IOException("Workspace must not use symbolic links");
        Path memory = Path.of(properties.memory().path()).toAbsolutePath().normalize();
        if (memory.startsWith(directory)) throw new IOException("Memory must be stored outside the agent workspace");
        return directory;
    }

    @Bean public AgentsMdLoader agentsMdLoader() { return new AgentsMdLoader(Path.of(".").toAbsolutePath().normalize()); }
    @Bean public SkillLoader skillLoader() { return new SkillLoader(Path.of(".").toAbsolutePath().normalize()); }

    @Bean
    public MarketplaceSearchTool marketplaceSearchTool(WebClient.Builder builder,
                                                       AssistantProperties props) {
        return new MarketplaceSearchTool(builder, props.tools().webSearchBaseUrl());
    }
}