package com.mishai.assistant.memory;

import com.mishai.assistant.core.InMemoryContextManager;
import com.mishai.assistant.llm.FakeLlmGateway;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class MemorySessionTest {
    @Test void remembersAtEndAndRecallsAtBeginningOfNextSession() {
        var stored = new ArrayList<String>();
        LongTermMemory memory = new LongTermMemory() {
            public void remember(String text) { stored.add(text); }
            public List<String> recall(String query) { return List.copyOf(stored); }
        };
        var context = new InMemoryContextManager(100);
        var gateway = new FakeLlmGateway().enqueueText("Проект на Java 21");
        var session = new MemorySession(context, memory, gateway, "extract facts", true);
        session.begin("Проект на Java 21");
        context.appendUserMessage("Проект на Java 21");
        context.appendAssistantMessage("понятно");
        session.finish();
        assertEquals(List.of("Проект на Java 21"), stored);
        assertTrue(context.messages().isEmpty());
        session.begin("Какая версия Java?");
        assertTrue(context.messages().getFirst().toString().contains("Проект на Java 21"));
    }
    @Test void disabledMemoryDoesNotConsumeFakeModelResponses() {
        var ctx = new InMemoryContextManager(100);
        var gateway = new FakeLlmGateway().enqueueText("unused");
        var session = new MemorySession(ctx, LongTermMemory.disabled(), gateway, "facts", false);
        session.begin("hi"); ctx.appendUserMessage("hi"); session.finish();
        assertEquals(1, gateway.pendingScripted());
        assertTrue(ctx.messages().isEmpty());
    }
}
