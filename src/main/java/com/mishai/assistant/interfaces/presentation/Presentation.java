package com.mishai.assistant.interfaces.presentation;

import com.mishai.assistant.core.AgentResponse;
import com.mishai.assistant.observability.TokenUsageTracker;
import com.mishai.assistant.tools.ToolRegistry;

import java.util.Locale;

/** Shared, side-effect-free presentation for both interfaces. */
public final class Presentation {
    private Presentation() {}

    public static final String HELP = """
            /new   — новый общий диалог
            /stats — статистика токенов
            /help  — справка
            /menu  — главное меню
            /tools — зарегистрированные инструменты

            Напиши обычное сообщение, чтобы обратиться к ассистенту.
            """.strip();

    public static String answer(AgentResponse response) {
        return switch (response) {
            case AgentResponse.Ok ok -> ok.text() == null || ok.text().isBlank() ? "(Пустой ответ)" : ok.text();
            case AgentResponse.Error error -> error.message() == null ? "Не удалось обработать запрос" : error.message();
        };
    }

    public static String number(long value) {
        return String.format(Locale.US, "%,d", value).replace(',', ' ');
    }

    public static String meter(long prompt, long completion) {
        double sum = (double) prompt + completion;
        int filled = sum == 0 ? 0 : (int) Math.round(12 * prompt / sum);
        filled = Math.max(0, Math.min(12, filled));
        return sum == 0 ? "░".repeat(12) : "█".repeat(filled) + "▒".repeat(12 - filled);
    }

    public static String tools(ToolRegistry registry) {
        var names = registry.definitions().stream().map(t -> t.name()).sorted().toList();
        return "Зарегистрировано: " + names.size() + (names.isEmpty() ? "" : "\n\n• " + String.join("\n• ", names));
    }

    public static String stats(TokenUsageTracker tracker) {
        var usage = tracker.snapshot();
        StringBuilder text = new StringBuilder("Статистика с запуска\n\n");
        text.append("LLM-вызовы: ").append(number(usage.calls())).append('\n');
        text.append("Всего токенов: ").append(number(usage.total())).append('\n');
        text.append(meter(usage.prompt(), usage.completion())).append('\n');
        text.append("Вход: ").append(number(usage.prompt())).append("  |  Выход: ").append(number(usage.completion())).append('\n');
        if (!usage.models().isEmpty()) {
            text.append("\nПо моделям:\n");
            usage.models().forEach((model, value) -> text.append("• ").append(model).append(": ")
                    .append(number(value.total())).append(" токенов / ").append(number(value.calls())).append(" выз.\n"));
        }
        return text.append("\nТолько chat/completions с usage; без embeddings и расчёта стоимости.").toString();
    }
}
