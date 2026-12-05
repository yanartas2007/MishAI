package com.mishai.assistant.core;

import com.mishai.assistant.config.AssistantProperties.Agent.Context;
import com.mishai.assistant.llm.*;
import com.mishai.assistant.tools.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class ContextCompactionTest {
    private static InMemoryContextManager context(LlmGateway gateway, int limit, int preserve) {
        // One message = 10 fake tokens, so the boundary is deterministic.
        return new InMemoryContextManager(gateway, messages -> messages.size() * 10,
                new Context(limit, 0.6, preserve, "estimate", null, "summary-model"),
                "base system", "summary instruction");
    }

    @Test void belowThresholdDoesNotCallGateway() {
        var gateway = new FakeLlmGateway().enqueueText("unused");
        var ctx = context(gateway, 100, 2);
        ctx.appendUserMessage("question");
        var before = ctx.messages();
        ctx.maybeCompact();
        assertEquals(before, ctx.messages());
        assertEquals(1, gateway.pendingScripted());
    }

    @Test void compactsOldTurnsAndKeepsSystemAndRecentMessages() {
        var gateway = new FakeLlmGateway(request -> {
            assertEquals("summary-model", request.model());
            assertTrue(request.tools().isEmpty());
            assertTrue(request.messages().get(1).toString().contains("old"));
            assertFalse(request.messages().get(1).toString().contains("recent"));
            return new ChatResponse("old facts", List.of(), new Usage(1, 1, 2));
        });
        var ctx = context(gateway, 90, 2);
        for (int i = 0; i < 3; i++) {
            ctx.appendUserMessage("old " + i);
            ctx.appendAssistantMessage("answer " + i);
        }
        ctx.appendUserMessage("recent");
        ctx.appendAssistantMessage("current answer");
        ctx.maybeCompact();
        assertEquals(3, ctx.messages().size());
        assertTrue(((ChatMessage.System) ctx.messages().getFirst()).content().contains("base system"));
        assertTrue(ctx.messages().getFirst().toString().contains("old facts"));
        assertEquals(new ChatMessage.User("recent"), ctx.messages().get(1));
        ctx.maybeCompact();
    }

    @Test void neverSplitsToolCallFromItsResult() {
        var gateway = new FakeLlmGateway().enqueueText("summary").enqueueText("must remain unused");
        var ctx = context(gateway, 120, 4);
        ctx.appendUserMessage("old");
        ctx.appendAssistantMessage("answer");
        ctx.appendUserMessage("tools");
        var call = new ToolCall("id", "echo", Map.of());
        ctx.appendAssistantToolCalls("", List.of(call));
        ctx.appendToolResult("id", "echo", ToolResult.ok("result"));
        ctx.appendAssistantMessage("finished");
        ctx.appendUserMessage("next");
        var recent = ctx.messages().subList(3, 8);
        ctx.maybeCompact();
        assertEquals(recent, ctx.messages().subList(1, 6));
        assertEquals(1, gateway.pendingScripted());
        ctx.maybeCompact();
        assertEquals(1, gateway.pendingScripted());
    }

    @Test void compactionFailureBelowHardLimitPreservesHistory() {
        var ctx = context(req -> { throw new LlmGatewayException("unavailable"); }, 70, 1);
        ctx.appendUserMessage("old"); ctx.appendAssistantMessage("answer");
        ctx.appendUserMessage("new"); ctx.appendAssistantMessage("answer");
        var before = ctx.messages(); ctx.maybeCompact();
        assertEquals(before, ctx.messages());
    }

    @Test void oversizedActiveTurnReturnsExplicitErrorInsteadOfLooping() {
        var ctx = context(new FakeLlmGateway(), 20, 1);
        ctx.appendUserMessage("current");
        ctx.appendAssistantToolCalls("", List.of(new ToolCall("id", "echo", Map.of())));
        ctx.appendToolResult("id", "echo", ToolResult.ok("result"));
        assertThrows(LlmGatewayException.class, ctx::maybeCompact);
        assertEquals(4, ctx.messages().size());
    }
}
