package com.mishai.assistant.interfaces.presentation;

import com.mishai.assistant.core.AgentResponse;
import com.mishai.assistant.llm.Usage;
import com.mishai.assistant.observability.TokenUsageTracker;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PresentationTest {
    @Test void formatsActualUsage() {
        var tracker = new TokenUsageTracker();
        tracker.record("deepseek-flash", new Usage(1000, 500, 1500));
        String report = Presentation.stats(tracker);
        assertTrue(report.contains("LLM-вызовы: 1"));
        assertTrue(report.contains("Всего токенов: 1 500"));
        assertTrue(report.contains("deepseek-flash: 1 500 токенов / 1 выз."));
        assertEquals("████████▒▒▒▒", Presentation.meter(1000, 500));
        assertEquals("░".repeat(12), Presentation.meter(0, 0));
    }

    @Test void rendersBlankAnswersSafely() {
        assertEquals("(Пустой ответ)", Presentation.answer(AgentResponse.ok(" ")));
        assertEquals("Не удалось обработать запрос", Presentation.answer(AgentResponse.error(null)));
    }
}
