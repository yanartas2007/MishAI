package com.mishai.assistant.sandbox;

import com.mishai.assistant.config.AssistantProperties.Sandbox;
import com.mishai.assistant.tools.shell.RunShellTool;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class ContainerExecutorTest {
    @TempDir Path temp;
    private Sandbox config(boolean enabled) { return new Sandbox(enabled, temp.toString(), "bash:5.2", "powershell:7", 1, 256, 2); }
    @Test void usesDockerAndPassesCommandAsOneArgument() {
        String script = "echo hi; echo there";
        var args = new ContainerExecutor(config(true), "Linux").command("test", script);
        assertEquals("docker", args.getFirst());
        assertTrue(args.contains("--network=none"));
        assertTrue(args.contains("--read-only"));
        assertTrue(args.contains("--cap-drop=ALL"));
        assertTrue(args.contains("--memory=256m"));
        assertTrue(args.contains("--cpus=1.0"));
        assertTrue(args.contains("bash"));
        assertEquals(script, args.getLast());
    }
    @Test void choosesPowerShellOnWindowsAndBashOnMac() {
        assertTrue(new ContainerExecutor(config(true), "Windows 11").command("test", "Get-Location").contains("pwsh"));
        assertTrue(new ContainerExecutor(config(true), "Mac OS X").command("test", "pwd").contains("bash"));
    }
    @Test void disabledSandboxDoesNotExecute() {
        var tool = new RunShellTool(new ContainerExecutor(config(false)));
        assertTrue(tool.execute(Map.of("command", "echo test")).isError());
        assertTrue(tool.execute(Map.of()).isError());
    }
    @Test void mapsExitCodeAndTimeoutToToolErrors() {
        var failing = new ContainerExecutor(config(true)) {
            @Override public Result execute(String command) { return new Result(2, false, "bad command"); }
        };
        assertTrue(new RunShellTool(failing).execute(Map.of("command", "test")).isError());
        var timedOut = new ContainerExecutor(config(true)) {
            @Override public Result execute(String command) { return new Result(-1, true, ""); }
        };
        assertTrue(new RunShellTool(timedOut).execute(Map.of("command", "test")).output().contains("Timeout"));
    }
}
