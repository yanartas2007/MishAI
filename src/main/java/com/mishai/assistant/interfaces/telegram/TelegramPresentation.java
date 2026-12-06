package com.mishai.assistant.interfaces.telegram;

import com.mishai.assistant.interfaces.presentation.Presentation;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** A deliberately small Markdown subset, rendered into Telegram-safe HTML. */
final class TelegramPresentation {
    static final String NEW = "💬 Новый диалог";
    static final String STATS = "📊 Статистика";
    static final String REMINDERS = "🔔 Напоминания";
    static final String CALENDAR = "📅 Календарь";
    static final String HELP = "❔ Помощь";
    static final String MENU = "◈ Меню";
    static final String TOOLS = "🧩 Инструменты";
    static final String WELCOME = """
            🐻 **МИИША / MishAI**
            ━━━━━━━━━━━━━━━
            Твой персональный ИИ-ассистент.

            💬 Диалог общий с консолью
            🧩 Инструменты и интеграции
            🔔 Напоминания и календарь

            Напиши сообщение или выбери действие в меню.
            """.strip();
    static final String HELP_TEXT = "◈ **Навигация**\n━━━━━━━━━━━━━━━\n" + Presentation.HELP;
    private static final Pattern MARKDOWN = Pattern.compile("```(?:[\\w+.#-]+)?\\r?\\n([\\s\\S]*?)```|\\*\\*([^*\\r\\n]+)\\*\\*|`([^`\\r\\n]+)`");

    private TelegramPresentation() {}

    static String command(String input) {
        return switch (input.strip()) {
            case NEW -> "/new";
            case STATS -> "/stats";
            case REMINDERS -> "Покажи список моих напоминаний, ничего не изменяя.";
            case CALENDAR -> "Покажи ближайшие события моего календаря, ничего не изменяя.";
            case HELP -> "/help";
            case MENU -> "/menu";
            case TOOLS -> "/tools";
            default -> input.strip();
        };
    }

    static List<String> split(String text, int limit) {
        if (limit < 2) throw new IllegalArgumentException("limit must be >= 2");
        List<String> parts = new ArrayList<>();
        for (int start = 0; start < text.length();) {
            int end = Math.min(start + limit, text.length());
            if (end < text.length() && Character.isHighSurrogate(text.charAt(end - 1))) end--;
            parts.add(text.substring(start, end));
            start = end;
        }
        return parts;
    }

    static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    static String html(String text) {
        var matcher = MARKDOWN.matcher(text);
        var output = new StringBuilder();
        int last = 0;
        while (matcher.find()) {
            output.append(escape(text.substring(last, matcher.start())));
            if (matcher.group(1) != null) output.append("<pre>").append(escape(matcher.group(1))).append("</pre>");
            else if (matcher.group(2) != null) output.append("<b>").append(escape(matcher.group(2))).append("</b>");
            else output.append("<code>").append(escape(matcher.group(3))).append("</code>");
            last = matcher.end();
        }
        return output.append(escape(text.substring(last))).toString();
    }
}
