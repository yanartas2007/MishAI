package com.mishai.assistant.core.token;

import com.knuddels.jtokkit.Encodings;
import com.knuddels.jtokkit.api.Encoding;
import com.knuddels.jtokkit.api.EncodingType;
import com.mishai.assistant.llm.ChatMessage;
import java.util.List;

public class JtokkitTokenCounter implements TokenCounter {
    private final Encoding encoding;

    public JtokkitTokenCounter(String encoding) {
        this.encoding = Encodings.newDefaultEncodingRegistry().getEncoding(EncodingType.valueOf(encoding));
    }

    @Override
    public int count(List<ChatMessage> messages) {
        // Включаем служебные поля и аргументы инструментов; это оценка wire overhead.
        return 3 + messages.stream().mapToInt(m -> 4 + encoding.countTokensOrdinary(m.toString())).sum();
    }
}
