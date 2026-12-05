package com.mishai.assistant.interfaces.shared;

import com.mishai.assistant.core.*;
import com.mishai.assistant.llm.*;
import com.mishai.assistant.memory.*;
import com.mishai.assistant.tools.SimpleToolRegistry;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class AgentTaskQueueTest {
    private static AgentTaskQueue queue(InMemoryContextManager context, LlmGateway gateway, int capacity) {
        return new AgentTaskQueue(new AgentLoop(gateway, new SimpleToolRegistry(), context, 2),
                new MemorySession(context, LongTermMemory.disabled(), gateway, "", false), capacity);
    }

    @Test void requestsShareOneContextAndResetIsOrdered() throws Exception {
        var context = new InMemoryContextManager(100);
        var gateway = new FakeLlmGateway(request -> new ChatResponse("messages=" + request.messages().size(), List.of(), null));
        try (var queue = queue(context, gateway, 8)) {
            var cli = queue.submit("CLI input");
            var telegram = queue.submit("Telegram input");
            var reset = queue.submit("/new");
            var next = queue.submit("new session");
            assertEquals(AgentResponse.ok("messages=1"), cli.get(5, TimeUnit.SECONDS));
            assertEquals(AgentResponse.ok("messages=3"), telegram.get(5, TimeUnit.SECONDS));
            assertEquals(AgentResponse.ok("Новая сессия"), reset.get(5, TimeUnit.SECONDS));
            assertEquals(AgentResponse.ok("messages=1"), next.get(5, TimeUnit.SECONDS));
        }
        assertTrue(context.messages().isEmpty());
    }

    @Test void boundedQueueRejectsExcessAndExecutesSerially() throws Exception {
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var context = new InMemoryContextManager(100);
        var gateway = new FakeLlmGateway(request -> {
            entered.countDown();
            try { if (!release.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("timeout"); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
            return new ChatResponse("ok", List.of(), null);
        });
        var queue = queue(context, gateway, 1);
        try {
            var first = queue.submit("first");
            assertTrue(entered.await(5, TimeUnit.SECONDS));
            var second = queue.submit("second");
            assertFalse(second.isDone());
            assertInstanceOf(AgentResponse.Error.class, queue.submit("third").get(5, TimeUnit.SECONDS));
            release.countDown();
            assertEquals(AgentResponse.ok("ok"), first.get(5, TimeUnit.SECONDS));
            assertEquals(AgentResponse.ok("ok"), second.get(5, TimeUnit.SECONDS));
        } finally { release.countDown(); queue.close(); }
        assertInstanceOf(AgentResponse.Error.class, queue.submit("closed").join());
    }
}
