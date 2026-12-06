package com.mishai.assistant.interfaces.telegram;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TelegramPresentationTest {
    @Test void escapesHtmlAndSupportsSmallMarkdownSubset() {
        assertEquals("&lt;x&gt; &amp; <b>bold</b> <code>a &lt; b</code>",
                TelegramPresentation.html("<x> & **bold** `a < b`"));
        assertEquals("<pre>List&lt;String&gt;\n</pre>", TelegramPresentation.html("```java\nList<String>\n```"));
        assertEquals("**unfinished", TelegramPresentation.html("**unfinished"));
    }

    @Test void buttonsMapToExistingCommands() {
        assertEquals("/new", TelegramPresentation.command(TelegramPresentation.NEW));
        assertEquals("/stats", TelegramPresentation.command(TelegramPresentation.STATS));
        assertEquals("/help", TelegramPresentation.command(TelegramPresentation.HELP));
        assertEquals("/menu", TelegramPresentation.command(TelegramPresentation.MENU));
        assertEquals("/tools", TelegramPresentation.command(TelegramPresentation.TOOLS));
        assertTrue(TelegramPresentation.command(TelegramPresentation.REMINDERS).contains("ничего не изменяя"));
        assertEquals("обычный текст", TelegramPresentation.command("обычный текст"));
    }

    @Test void longMessagesKeepSurrogatePairsTogether() {
        String input = "x".repeat(3999) + "🐻" + "end";
        var chunks = TelegramPresentation.split(input, 4000);
        assertEquals(input, String.join("", chunks));
        assertEquals(3999, chunks.getFirst().length());
        assertTrue(chunks.getLast().startsWith("🐻"));
    }
}
