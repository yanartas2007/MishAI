package com.mishai.assistant.interfaces.telegram;

/** Reject groups, other users and missing IDs before forwarding any request to the agent. */
public final class TelegramAccess {
    private TelegramAccess() {}

    public static boolean allowed(long owner, Long userId, Long chatId, boolean privateChat) {
        return owner > 0 && privateChat && userId != null && chatId != null
                && userId == owner && chatId == owner;
    }
}
