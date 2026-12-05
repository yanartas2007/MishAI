package com.mishai.assistant.interfaces.telegram;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TelegramAccessTest {
    @Test void onlyOwnerInPrivateChat() {
        assertTrue(TelegramAccess.allowed(123, 123L, 123L, true));
        assertFalse(TelegramAccess.allowed(123, 456L, 456L, true));
        assertFalse(TelegramAccess.allowed(123, 123L, -10L, false));
        assertFalse(TelegramAccess.allowed(123, null, 123L, true));
        assertFalse(TelegramAccess.allowed(0, 0L, 0L, true));
    }

    @Test void splitPreservesUnicodeAndLength() {
        String input = "abc😀def";
        var chunks = TelegramBotRunner.split(input, 4);
        assertEquals(input, String.join("", chunks));
        assertTrue(chunks.stream().allMatch(s -> s.length() <= 4 && !Character.isHighSurrogate(s.charAt(s.length() - 1))));
    }
}
