package com.mishai.assistant.sandbox;

import com.mishai.assistant.config.AssistantProperties.Sandbox;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Runs only Docker CLI commands on the host; user commands run inside Linux containers. */
public class ContainerExecutor {
    private static final int OUTPUT_LIMIT = 16_384;
    private final Sandbox config;
    private final Path workspace;
    private final String os;

    public ContainerExecutor(Sandbox config) {
        this(config, System.getProperty("os.name"));
    }

    public ContainerExecutor(Sandbox config, String os) {
        this.config = config;
        this.workspace = Path.of(config.workspace()).toAbsolutePath().normalize();
        this.os = os.toLowerCase(Locale.ROOT);
    }

    public record Result(int exitCode, boolean timedOut, String output) {}

    public List<String> command(String name, String script) {
        boolean windows = os.startsWith("windows");
        List<String> args = new ArrayList<>(List.of("docker", "run", "--rm", "--name", name,
                "--pull=never", "--network=none", "--read-only", "--cap-drop=ALL",
                "--security-opt=no-new-privileges", "--pids-limit=64", "--user=" + containerUser(),
                "--cpus=" + config.cpus(), "--memory=" + config.memoryMb() + "m",
                "--memory-swap=" + config.memoryMb() + "m", "--tmpfs", "/tmp:rw,noexec,nosuid,nodev,size=32m,mode=1777",
                "--mount", "type=bind,source=" + workspace + ",target=/workspace",
                "--workdir", "/workspace", "--env", "HOME=/tmp", "--entrypoint", windows ? "pwsh" : "bash",
                windows ? config.powershellImage() : config.linuxImage()));
        args.addAll(windows ? List.of("-NoLogo", "-NoProfile", "-NonInteractive", "-Command", script)
                : List.of("--noprofile", "--norc", "-c", script));
        return List.copyOf(args);
    }

    private String containerUser() {
        // On Linux use the non-root owner of the workspace to allow normal file writes.
        if (os.startsWith("linux")) {
            try {
                int uid = ((Number) Files.getAttribute(workspace, "unix:uid")).intValue();
                int gid = ((Number) Files.getAttribute(workspace, "unix:gid")).intValue();
                if (uid > 0) return uid + ":" + gid;
            } catch (IOException | UnsupportedOperationException | IllegalArgumentException ignored) {
                // On Docker Desktop or unavailable Unix attributes use nobody.
            }
        }
        return "65534:65534";
    }

    public Result execute(String script) throws IOException, InterruptedException {
        if (!config.enabled()) throw new IOException("Sandbox disabled");
        if (script == null || script.isBlank()) throw new IllegalArgumentException("Empty command");
        Files.createDirectories(workspace);
        if (Files.isSymbolicLink(workspace) || !workspace.toRealPath().equals(workspace)) {
            throw new IOException("Workspace must not be a symbolic link; use a dedicated directory");
        }
        if (workspace.toString().contains(",") || workspace.toString().contains("\"")) {
            throw new IOException("Unsupported workspace path for Docker --mount");
        }
        String name = "mishai-" + UUID.randomUUID();
        Process process = new ProcessBuilder(command(name, script)).redirectErrorStream(true).start();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        Thread reader = Thread.startVirtualThread(() -> {
            try (InputStream in = process.getInputStream()) {
                byte[] buffer = new byte[4096];
                int n;
                while ((n = in.read(buffer)) != -1) {
                    synchronized (output) { output.write(buffer, 0, Math.min(n, OUTPUT_LIMIT - output.size())); }
                }
            } catch (IOException ignored) { /* process terminated */ }
        });
        boolean finished = false;
        try {
            finished = process.waitFor(config.timeoutSeconds(), TimeUnit.SECONDS);
            if (finished) reader.join(1000);
            synchronized (output) {
                String text = output.toString(StandardCharsets.UTF_8);
                if (output.size() == OUTPUT_LIMIT) text += "\n[output truncated]";
                return new Result(finished ? process.exitValue() : -1, !finished, text);
            }
        } finally {
            if (!finished) {
                process.destroyForcibly();
                // Kill the actual container too, not just its attached Docker client.
                Process cleanup = new ProcessBuilder("docker", "rm", "-f", name)
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                        .redirectError(ProcessBuilder.Redirect.DISCARD).start();
                if (!cleanup.waitFor(5, TimeUnit.SECONDS)) cleanup.destroyForcibly();
            }
            process.getInputStream().close();
        }
    }
}
