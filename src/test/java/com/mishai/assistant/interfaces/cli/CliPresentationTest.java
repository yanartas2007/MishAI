package com.mishai.assistant.interfaces.cli;

import com.mishai.assistant.core.AgentResponse;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

class CliPresentationTest {
    @Test void plainOutputDoesNotContainAnsi() throws Exception {
        var bytes = new ByteArrayOutputStream();
        var cli = new CliPresentation(new PrintStream(bytes, true, StandardCharsets.UTF_8), false, false);
        cli.welcome("deepseek-flash", false, false, false, 4);
        cli.reply(cli.await(CompletableFuture.completedFuture(AgentResponse.ok("hi\033[31m"))), 0);
        var output = bytes.toString(StandardCharsets.UTF_8);
        assertFalse(output.contains("\033"));
        assertTrue(output.contains("4 зарегистрировано"));
        assertTrue(output.contains("deepseek-flash"));
        assertTrue(output.contains("выключен"));
    }

    @Test void autoModeRespectsTerminalAndNoColor() {
        assertFalse(CliPresentation.colorEnabled("auto", false, false));
        assertFalse(CliPresentation.colorEnabled("auto", true, true));
        assertTrue(CliPresentation.colorEnabled("auto", true, false));
        assertTrue(CliPresentation.colorEnabled("always", false, false));
        assertFalse(CliPresentation.colorEnabled("never", true, false));
    }
}
