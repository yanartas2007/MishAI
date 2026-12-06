package com.mishai.assistant.interfaces.cli;

import com.mishai.assistant.core.AgentResponse;
import com.mishai.assistant.interfaces.presentation.Presentation;

import java.io.PrintStream;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** All console drawing is isolated from agent/session logic. */
final class CliPresentation {
    private static final String RESET = "\033[0m";
    private static final String PURPLE = "\033[95m";
    private static final String CYAN = "\033[96m";
    private static final String DIM = "\033[90m";
    private static final String RED = "\033[91m";
    private final PrintStream out;
    private final boolean color;
    private final boolean animate;
    private boolean drawing;

    CliPresentation(PrintStream out, boolean color, boolean animate) {
        this.out = out;
        this.color = color;
        this.animate = color && animate;
    }

    static boolean colorEnabled(String setting, boolean terminal, boolean noColor) {
        return switch (setting == null ? "auto" : setting.toLowerCase(Locale.ROOT)) {
            case "always" -> true;
            case "never" -> false;
            default -> terminal && !noColor;
        };
    }

    static String safe(String value) {
        if (value == null) return "";
        // Never allow model output to inject terminal control sequences.
        return value.replaceAll("[\\p{Cc}&&[^\\n\\t]]", "");
    }

    private String paint(String code, String value) { return color ? code + value + RESET : value; }

    synchronized void welcome(String model, boolean demo, boolean telegram, boolean memory, int tools) {
        out.println(paint(PURPLE, "╭─ M I S H A I  /  CONSOLE ───────────────────╮"));
        out.println(paint(CYAN, "   ◈  " + (demo ? "DEMO · FakeLlmGateway" : "Модель · " + safe(model))));
        out.println("   Telegram    " + (telegram ? "polling запущен" : "выключен"));
        out.println("   Память      " + (memory ? "включена" : "выключена"));
        out.println("   Инструменты " + tools + " зарегистрировано");
        out.println(paint(DIM, "   /help  ·  /new  ·  /stats  ·  /tools  ·  exit"));
        out.println(paint(PURPLE, "╰────────────────────────────────────────────╯"));
        out.println();
    }

    synchronized void prompt() { out.print(paint(PURPLE, "Ты ❯ ")); out.flush(); }

    synchronized void message(String title, String value) {
        clearProgress();
        out.println(paint(CYAN, "\n◆ " + title));
        out.println(safe(value));
        out.println();
    }

    synchronized void reply(AgentResponse response, long millis) {
        clearProgress();
        boolean error = response instanceof AgentResponse.Error;
        out.println(paint(error ? RED : PURPLE, "\n" + (error ? "! Ошибка" : "◆ МИИША"))
                + paint(DIM, String.format(Locale.ROOT, "  %.1f с", millis / 1000.0)));
        out.println(safe(Presentation.answer(response)));
        out.println();
    }

    AgentResponse await(CompletableFuture<AgentResponse> future) throws InterruptedException {
        long start = System.nanoTime();
        int frame = 0;
        if (!future.isDone() && !animate) message("МИИША", "Обрабатываю запрос…");
        try {
            while (true) {
                try {
                    return future.get(animate ? 130 : 4000, TimeUnit.MILLISECONDS);
                } catch (TimeoutException ignored) {
                    if (animate) progress(frame++, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
                } catch (ExecutionException e) {
                    return AgentResponse.error("Не удалось обработать запрос");
                }
            }
        } finally {
            synchronized (this) { clearProgress(); }
        }
    }

    private synchronized void progress(int frame, long millis) {
        String[] glyphs = {"⠋", "⠙", "⠹", "⠸", "⠼", "⠴", "⠦", "⠧", "⠇", "⠏"};
        out.print("\r" + paint(CYAN, glyphs[Math.floorMod(frame, glyphs.length)] + " МИИША обрабатывает запрос")
                + paint(DIM, String.format(Locale.ROOT, "  %.1f с", millis / 1000.0)) + "   ");
        out.flush();
        drawing = true;
    }

    private void clearProgress() {
        if (drawing) {
            out.print("\r\033[2K");
            out.flush();
            drawing = false;
        }
    }
}
